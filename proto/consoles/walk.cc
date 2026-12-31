// Tell code from data in a raw sample with Ghidra's own C++ SLEIGH engine.
//
//   walk <job file>
//   walk <job file> list|sweep|full      write what SLEIGH says, to compare it
//
// "list" takes the instructions of the job's list file, "sweep" every aligned position of every segment in every mode,
// "full" the lines "<address> <mode>" of standard input. Each line of the reply is
//   <address> <mode> <length> <operations> <hash of the text> <hash of the p-code>    (full: both written out)
// or, without p-code, "<address> <mode> nopcode|bad <hash of the text or 0>". apps/listing writes the same.
//
// The job file has one item per line:
//   sla <path>                       the compiled language
//   isa <mips|ppc|arm|x86|m68k|6502|z80|65816|spc700>
//   mode <n> <NAME=VAL,...>          context values of mode n ("-" for none)
//   seg <file> <offset> <address> <size>
//   seed <address> <mode>            known code. Followed without conditions
//   cand <address> <mode>            possible function. Kept only if all of its flow is clean
//   stopcall <address>               a call to this address does not return
//   out <path>                       writes "<start> <end> <mode>" for each code range (end is exclusive)
//   list <path>                      writes "<address> <length> <mode> <text>" for each instruction
//
// A call from a candidate is a new candidate. A candidate is clean when each path decodes, stays in the image, does not start inside
// an accepted instruction, and does not run through 4 zero instructions in a row (12 on MIPS, where zero is nop).
// Context changes that a constructor makes with globalset are off. Each mode has its own
// engine with fixed context values, so the result does not depend on the order of decoding.
#include "loadimage.hh"
#include "sleigh.hh"
#include <algorithm>
#include <fstream>
#include <iostream>
#include <map>
#include <memory>
#include <set>
#include <sstream>
#ifdef _WIN32
#include <fcntl.h>
#include <io.h>
#endif

using namespace ghidra;
using std::map; using std::set; using std::string; using std::vector;

struct Seg { uintb addr; vector<uint1> data; };

struct Image : LoadImage {
  vector<Seg> segs;
  Image() : LoadImage("sample") {}
  const Seg *find(uintb a) const {
    for (const Seg &s : segs) if (a >= s.addr && a - s.addr < s.data.size()) return &s;
    return nullptr;
  }
  int byte(uintb a) const { const Seg *s = find(a); return s ? s->data[a - s->addr] : -1; }
  void loadFill(uint1 *ptr, int4 size, const Address &addr) override {
    for (int4 i = 0; i < size; ++i) { int b = byte(addr.getOffset() + i); ptr[i] = b < 0 ? 0 : b; }
  }
  string getArchType(void) const override { return "sample"; }
  void adjustVma(long) override {}
};

struct Engine {
  ContextInternal ctx;
  std::unique_ptr<Sleigh> trans;
  Engine(Image &img, const string &sla, const string &vals) {
    trans.reset(new Sleigh(&img, &ctx));
    DocumentStorage store;
    std::istringstream xml("<sleigh>" + sla + "</sleigh>");
    store.registerTag(store.parseDocument(xml)->getRoot());
    trans->initialize(store);
    std::istringstream in(vals);
    for (string kv; vals != "-" && std::getline(in, kv, ',');) {
      size_t eq = kv.find('=');
      ctx.setVariableDefault(kv.substr(0, eq), std::stoul(kv.substr(eq + 1), nullptr, 0));
    }
    trans->allowContextSet(false);
  }
};

struct Text : AssemblyEmit {
  string s;
  void dump(const Address &, const string &m, const string &b) override { s = b.empty() ? m : m + " " + b; }
};

struct Flow : PcodeEmit {
  AddrSpace *ram; uintb self; int4 ops = 0;
  bool falls = true; vector<uintb> jumps, calls;
  void dump(const Address &, OpCode opc, VarnodeData *, VarnodeData *v, int4) override {
    ops += 1;
    last = opc;
    bool here = (opc == CPUI_BRANCH || opc == CPUI_CBRANCH || opc == CPUI_CALL) && v[0].space == ram;
    if (here && opc == CPUI_CALL) calls.push_back(v[0].offset);
    if (here && opc != CPUI_CALL) jumps.push_back(v[0].offset);
    cond = cond || opc == CPUI_CBRANCH;
    lastrel = opc == CPUI_BRANCH && v[0].space->getType() == IPTR_CONSTANT;
  }
  OpCode last = CPUI_COPY; bool cond = false, lastrel = false;
  void finish() {
    bool end = (last == CPUI_BRANCH && !lastrel) || last == CPUI_BRANCHIND || last == CPUI_RETURN;
    falls = !end;
  }
};

struct Insn { int4 len; int mode; };

struct Walker {
  Image img; string isa; map<int, std::unique_ptr<Engine>> eng;
  map<uintb, Insn> done; set<uintb> stop;
  uint8 bad = 0, unimpl = 0, clash = 0, external = 0, ops = 0;
  set<uintb> badat;
  map<string, int> why;                          // reasons to drop a candidate
  map<uint4, int> badword;                       // first 4 bytes of each instruction that did not decode
  vector<std::pair<uintb, int>> called;          // calls from accepted candidates
  bool drop(const char *reason) { why[reason] += 1; return false; }

  int modeAfter(uintb a, int mode) const {      // the mode of the next instruction
    if (isa != "65816") return mode;
    int op = img.byte(a), v = img.byte(a + 1);   // rep and sep: bit 0 of mode is X, bit 1 is M
    int bits = ((v >> 4) & 1) | ((v >> 4) & 2);
    return op == 0xc2 ? mode & ~bits : op == 0xe2 ? mode | bits : mode;
  }
  bool zero(uintb a, int4 n) const { for (int4 i = 0; i < n; ++i) if (img.byte(a + i)) return false; return true; }
  bool inside(const map<uintb, Insn> &m, uintb a) const { // a is in the middle of an instruction
    auto it = m.upper_bound(a);
    if (it == m.begin()) return false;
    --it;
    return it->first != a && it->first + it->second.len > a;
  }

  // Follow the flow from one address. Returns false if a candidate is not clean.
  bool walk(uintb start, int mode0, bool trusted) {
    map<uintb, Insn> fresh;
    struct Item { uintb a; int mode; int zeros; };
    vector<Item> work{{start, mode0, 0}};
    vector<uintb> badHere; vector<std::pair<uintb, int>> calls; uint8 un = 0, ext = 0, op = 0, cl = 0;
    while (!work.empty()) {
      Item w = work.back(); work.pop_back();
      while (true) {
        if (!img.find(w.a)) { if (!trusted) return drop("leaves_image"); ext += 1; break; }
        auto d = done.find(w.a);
        if (d != done.end()) { if (d->second.mode != w.mode) { if (!trusted) return drop("mode"); cl += 1; } break; }
        if (fresh.count(w.a)) { if (!trusted && fresh[w.a].mode != w.mode) return drop("mode"); break; }
        if (inside(done, w.a) || inside(fresh, w.a)) { if (!trusted) return drop("overlap"); cl += 1; break; }
        Sleigh &tr = *eng.at(w.mode)->trans;
        Address at(tr.getDefaultCodeSpace(), w.a);
        Text text; Flow flow; flow.ram = tr.getDefaultCodeSpace(); flow.self = w.a;
        int4 len, step;
        try {
          len = tr.printAssembly(text, at);
          try { step = tr.oneInstruction(flow, at); flow.finish(); }
          catch (UnimplError &e) { step = e.instruction_length; un += 1; }
        } catch (LowlevelError &e) {
          uint4 b = 0;
          for (int4 i = 0; i < 4; ++i) b = b << 8 | (img.byte(w.a + i) & 255);
          badword[b] += 1;
          if (!trusted) return drop("bad_decode");
          badHere.push_back(w.a); break;
        }
        op += flow.ops;
        w.zeros = zero(w.a, len) ? w.zeros + 1 : 0;
        if (w.zeros >= (isa == "mips" ? 12 : 4)) { if (!trusted) return drop("zeros"); badHere.push_back(w.a); break; }
        fresh[w.a] = {len, w.mode};
        if (step > len) {                         // the instruction in the delay slot
          Address slot = at + len; int4 l2 = 4;
          try { l2 = tr.printAssembly(text, slot); } catch (LowlevelError &) { if (!trusted) return drop("bad_decode"); }
          fresh[w.a + len] = {l2, w.mode};
        }
        int other = w.mode;
        if (isa == "arm") {
          if (text.s.compare(0, 3, "blx") == 0 && !flow.calls.empty()) other = w.mode ^ 1;
          if (w.mode == 1 && img.byte(w.a) == 0x78 && img.byte(w.a + 1) == 0x47) { // Thumb "bx pc"
            work.push_back({(w.a + 4) & ~uintb(3), 0, 0}); break;
          }
        }
        for (uintb t : flow.jumps) {
          if (!img.find(t)) { if (!trusted) return drop("leaves_image"); ext += 1; continue; }
          work.push_back({t, w.mode, 0});
        }
        bool halt = false;
        for (uintb t : flow.calls) {
          halt = halt || stop.count(t);
          if (!img.find(t)) { ext += 1; continue; }
          if (trusted) work.push_back({t, other, 0}); else calls.push_back({t, other});
        }
        if (!flow.falls || halt) break;
        if (isa == "6502" && img.byte(w.a) == 0xd0 && (img.byte(w.a - 2) == 0xa9 || img.byte(w.a - 2) == 0xa2 || img.byte(w.a - 2) == 0xa0)
            && img.byte(w.a - 1) != 0) break;       // "lda #1, bne": the branch is always taken
        w.mode = modeAfter(w.a, w.mode);
        w.a += step;
      }
    }
    called.insert(called.end(), calls.begin(), calls.end());
    done.insert(fresh.begin(), fresh.end());
    bad += badHere.size(); badat.insert(badHere.begin(), badHere.end());
    unimpl += un; external += ext; ops += op; clash += cl;
    return true;
  }
};

struct Raw : PcodeEmit {
  std::ostringstream s; int4 ops = 0;
  void var(const VarnodeData &v) { s << " " << v.space->getIndex() << ":" << v.offset << ":" << v.size; }
  void dump(const Address &, OpCode opc, VarnodeData *out, VarnodeData *v, int4 n) override {
    s << (int)opc; ops += 1;
    if (out) var(*out); else s << " -";
    for (int4 i = 0; i < n; ++i) {
      if (i == 0 && (opc == CPUI_LOAD || opc == CPUI_STORE)) s << " 0:" << v[0].getSpaceFromConst()->getIndex() << ":" << v[0].size;
      else var(v[i]);
    }
    s << ";";
  }
};

static uint8 fnv(const string &s) { uint8 h = 0xcbf29ce484222325; for (unsigned char c : s) h = (h ^ c) * 0x100000001b3; return h; }

static void dumpOne(Engine &e, uintb a, int mode, bool full) {
  Sleigh &tr = *e.trans; Address at(tr.getDefaultCodeSpace(), a); Text t; Raw r;
  std::ostream &o = std::cout;
  o << std::hex << a << std::dec << " " << mode << " ";
  try { tr.printAssembly(t, at); }
  catch (LowlevelError &x) { o << "bad 0"; if (full) o << " " << x.explain; o << "\n"; return; }
  try {
    int4 len = tr.oneInstruction(r, at);
    o << len << " " << r.ops << " ";
    if (full) o << t.s << " | " << r.s.str(); else o << std::hex << fnv(t.s) << " " << fnv(r.s.str()) << std::dec;
  }
  catch (UnimplError &) { o << "nopcode "; if (full) o << t.s; else o << std::hex << fnv(t.s) << std::dec; }
  catch (LowlevelError &x) { o << "bad 1"; if (full) o << " " << x.explain; }
  o << "\n";
}

// The step between positions that can hold an instruction.
static int4 stepOf(const string &isa, int mode) {
  if (isa == "mips" || isa == "ppc" || isa == "rsp") return 4;
  if (isa == "arm") return mode ? 2 : 4;
  return isa == "m68k" ? 2 : 1;
}

static void dumpAll(Walker &w, const string &how, const string &list) {
  std::ios::sync_with_stdio(false);
  if (how == "sweep") {
    for (auto &m : w.eng) for (const Seg &s : w.img.segs)
      for (uintb i = 0; i < s.data.size(); i += stepOf(w.isa, m.first)) dumpOne(*m.second, s.addr + i, m.first, false);
    return;
  }
  std::ifstream f(list); std::istream &in = how == "full" ? std::cin : f;
  for (string line; std::getline(in, line);) {
    std::istringstream l(line); uintb a; int4 n = 0; int mode;
    l >> std::hex >> a >> std::dec; if (how == "list") l >> n;
    l >> mode; dumpOne(*w.eng.at(mode), a, mode, how == "full");
  }
}

int main(int argc, char **argv) {
  if (argc != 2 && argc != 3) { std::cerr << "usage: walk <job file> [list|sweep|full]\n"; return 2; }
#ifdef _WIN32
  _setmode(1, _O_BINARY); // no CR before a line end
#endif
  AttributeId::initialize(); ElementId::initialize();
  Walker w; string sla, out, list; map<int, string> modes;
  vector<std::pair<uintb, int>> seeds, cands;
  std::ifstream job(argv[1]);
  for (string line; std::getline(job, line);) {
    std::istringstream in(line); string k; in >> k;
    if (k == "sla") { std::getline(in >> std::ws, sla); }
    else if (k == "isa") in >> w.isa;
    else if (k == "mode") { int n; string v; in >> n >> v; modes[n] = v; }
    else if (k == "seg") {
      string f; uintb off, addr, size; in >> f >> std::setbase(0) >> off >> addr >> size;
      std::ifstream d(f, std::ios::binary); d.seekg(off);
      Seg s; s.addr = addr; s.data.resize(size); d.read((char *)s.data.data(), size);
      if ((uintb)d.gcount() != size) { std::cerr << "short segment " << line << "\n"; return 1; }
      w.img.segs.push_back(s);
    }
    else if (k == "seed" || k == "cand") { uintb a; int m; in >> std::setbase(0) >> a >> m; (k == "seed" ? seeds : cands).push_back({a, m}); }
    else if (k == "stopcall") { uintb a; in >> std::setbase(0) >> a; w.stop.insert(a); }
    else if (k == "out") in >> out;
    else if (k == "list") in >> list;
    else if (!k.empty()) { std::cerr << "unknown item " << line << "\n"; return 1; }
  }
  try { for (auto &m : modes) w.eng[m.first].reset(new Engine(w.img, sla, m.second)); }
  catch (LowlevelError &e) { std::cerr << "error: " << e.explain << "\n"; return 1; }
  if (argc == 3) { dumpAll(w, argv[2], list); return 0; }
  for (auto &s : seeds) w.walk(s.first, s.second, true);
  size_t fromSeeds = w.done.size(), kept = 0;
  set<std::pair<uintb, int>> tried;
  for (auto &c : cands) {
    w.called.push_back(c);
    while (!w.called.empty()) {
      auto n = w.called.back(); w.called.pop_back();
      if (tried.insert(n).second && !w.done.count(n.first)) kept += w.walk(n.first, n.second, false);
    }
  }

  std::ofstream o(out); size_t ranges = 0; uint8 bytes = 0;
  auto it = w.done.begin();
  while (it != w.done.end()) {
    uintb a = it->first, e = a; int m = it->second.mode;
    while (it != w.done.end() && it->first == e && it->second.mode == m) { e += it->second.len; ++it; }
    o << std::hex << "0x" << a << " 0x" << e << std::dec << " " << m << "\n"; ranges += 1; bytes += e - a;
  }
  if (!list.empty()) {
    std::ofstream l(list);
    for (auto &i : w.done) {
      Text t; Sleigh &tr = *w.eng.at(i.second.mode)->trans;
      try { tr.printAssembly(t, Address(tr.getDefaultCodeSpace(), i.first)); } catch (LowlevelError &e) { t.s = "BAD"; }
      l << std::hex << "0x" << i.first << std::dec << " " << i.second.len << " " << i.second.mode << " " << t.s << "\n";
    }
  }
  std::cout << "instructions=" << w.done.size() << " from_seeds=" << fromSeeds << " code_bytes=" << bytes
            << " ranges=" << ranges << " candidates_kept=" << kept << "/" << tried.size() << " bad_decodes=" << w.bad
            << " no_pcode=" << w.unimpl << " clashes=" << w.clash << " outside_image=" << w.external
            << " pcode_ops=" << w.ops << "\n";
  std::cout << "dropped:";
  for (auto &r : w.why) std::cout << " " << r.first << "=" << r.second;
  vector<std::pair<int, uint4>> top;
  for (auto &b : w.badword) top.push_back({b.second, b.first});
  std::sort(top.rbegin(), top.rend());
  std::cout << "\nbad words (" << top.size() << " kinds):";
  for (size_t i = 0; i < top.size() && i < 12; ++i) std::cout << " " << std::hex << std::setw(8) << std::setfill('0') << top[i].second << std::dec << "x" << top[i].first;
  std::cout << "\n";
  int n = 0;
  for (uintb a : w.badat) if (n++ < 8) std::cout << "bad at 0x" << std::hex << a << std::dec << "\n";
}
