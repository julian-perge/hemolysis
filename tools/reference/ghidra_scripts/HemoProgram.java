// Writes everything that Ghidra tells its decompiler about a program as one text file, with Ghidra's own encoders
// (DecompileCallback, XmlEncode), and the raw p-code of every instruction as another.
// Argument: <output dir>
//
// program.txt has one record for each line, with tabs between: kind, key, XML or text.
//   core -        <coretypes>                 options -   <optionslist>
//   space N       name of address space N      block A     last address, flags (r w x v), name
//   type NAME|ID  what getDataType answers     path PATH   namespace, as getNamespacePath answers
//   data A        symbol of data at A          label A     symbol of a place without data
//   undef A       last address: undefined bytes of read-only memory, each a symbol with a name made from its address
//   callee A      function A as others see it  own A       function A as it sees itself
//   exref A       external reference at A      extern A    the function behind it
//   comments A    <commentdb> of function A    name A      name of a place in code, for labels
//   tracked A     registers with known values at A, only where they differ from the function before
//   flow A        flow override of the instruction at A
//   body A        ranges of function A
//   string A      type name, length in bytes of the text or "-", text in UTF-8 as hex
//
// Ghidra's answers hold ids of symbols, which change with every new project. Here the id of a namespace is its path, that of a
// function is "@" and its address, that of a local variable is "@", the address of the function, "::" and its name, and the
// global namespace stays 0x0. The local variables of a function, which Ghidra gives in the order of its database, are sorted.
//@category Hemolysis
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

import ghidra.app.decompiler.*;
import ghidra.app.script.GhidraScript;
import ghidra.program.model.address.*;
import ghidra.program.model.data.*;
import ghidra.program.model.lang.Language;
import ghidra.program.model.listing.*;
import ghidra.program.model.mem.MemoryBlock;
import ghidra.program.model.pcode.*;
import ghidra.program.model.symbol.*;

public class HemoProgram extends GhidraScript {
	private PrintWriter out;
	private DecompileCallback cb;
	private PcodeDataTypeManager types;
	private final Set<String> wanted = new LinkedHashSet<>();
	private final Map<String, Long> ids = new TreeMap<>();
	private static final Pattern REF = Pattern.compile("<typeref name=\"([^\"]*)\" id=\"0x([0-9a-f]+)\"");
	private static final Pattern ID = Pattern.compile("(<(?:doc|parent|function|val|symbol) id=\")0x([0-9a-f]+)\"");
	private static final Pattern LOCALS = Pattern.compile("<symbollist>(.*?)</symbollist>", Pattern.DOTALL);
	private static final Pattern LOCAL = Pattern.compile("<mapsym>.*?</mapsym>", Pattern.DOTALL);

	private static String clean(String s) {
		return s.replace("\r", "&#xd;").replace("\n", "&#xa;").replace("\t", "&#x9;");
	}

	private void put(String kind, Object key, String text) {
		out.println(kind + "\t" + key + "\t" + clean(sorted(named(text))));
		Matcher m = REF.matcher(text);
		while (m.find()) {
			wanted.add(m.group(1) + "|" + m.group(2));
		}
	}

	private String named(String text) {
		return ID.matcher(text).replaceAll(m -> Matcher.quoteReplacement(m.group(1) + name(Long.parseUnsignedLong(m.group(2), 16)) + "\""));
	}

	private String name(long id) {
		if (id == 0) {
			return "0x0";
		}
		Symbol s = currentProgram.getSymbolTable().getSymbol(id);
		if (s == null) {
			throw new IllegalStateException("no symbol with the id " + Long.toHexString(id));
		}
		String path = s.getObject() instanceof Function && !s.isExternal() ? "@" + s.getAddress()
			: s.getObject() instanceof Variable v ? "@" + v.getFunction().getEntryPoint() + "::" + s.getName() : s.getName(true);
		Long other = ids.put(path, id);
		if (other != null && other != id) {
			throw new IllegalStateException("two symbols with the path " + path);
		}
		return path.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
	}

	private static String sorted(String text) {
		return LOCALS.matcher(text).replaceAll(m -> {
			List<String> locals = new ArrayList<>(LOCAL.matcher(m.group(1)).results().map(MatchResult::group).toList());
			Collections.sort(locals);
			String all = String.join("", locals);
			if (all.length() != m.group(1).length()) {
				throw new IllegalStateException("not only variables: " + m.group(1));
			}
			return Matcher.quoteReplacement("<symbollist>" + all + "</symbollist>");
		});
	}

	private interface Ask {
		void to(XmlEncode e) throws Exception;
	}

	private static String xml(Ask a) throws Exception {
		XmlEncode e = new XmlEncode(false);
		a.to(e);
		return e.toString();
	}

	@Override
	public void run() throws Exception {
		Path dir = Path.of(getScriptArgs()[0]);
		try (PrintWriter w = new PrintWriter(new BufferedWriter(new FileWriter(dir.resolve("program.txt").toFile(), StandardCharsets.UTF_8)))) {
			out = w;
			program();
		}
		pcode(dir.resolve("pcode.tsv"));
		println("program.txt and pcode.tsv in " + dir);
	}

	private void program() throws Exception {
		Language lang = currentProgram.getLanguage();
		Listing listing = currentProgram.getListing();
		SymbolTable symbols = currentProgram.getSymbolTable();
		DecompileOptions options = new DecompileOptions();
		options.grabFromProgram(currentProgram);
		types = new PcodeDataTypeManager(currentProgram, options.getNameTransformer());
		cb = new DecompileCallback(currentProgram, lang, currentProgram.getCompilerSpec(), types);
		DecompInterface ifc = new DecompInterface();
		ifc.setOptions(options);
		ifc.openProgram(currentProgram);
		put("core", "-", xml(e -> types.encodeCoreTypes(e)));
		put("options", "-", xml(e -> options.encode(e, ifc)));
		ifc.dispose();
		for (AddressSpace s : currentProgram.getAddressFactory().getAllAddressSpaces()) {
			put("space", s.getUnique(), s.getName());
		}
		for (MemoryBlock b : currentProgram.getMemory().getBlocks()) {
			put("block", b.getStart(), b.getEnd() + "\t" + (b.isRead() ? "r" : "-") + (b.isWrite() ? "w" : "-") + (b.isExecute() ? "x" : "-") + (b.isVolatile() ? "v" : "-") + "\t" + b.getName());
		}
		Address entry = null;
		// Data and labels, asked for from no function in particular.
		cb.setFunction(null, currentProgram.getMinAddress(), null);
		TreeSet<Address> places = new TreeSet<>();
		for (Data d : listing.getDefinedData(true)) {
			places.add(d.getMinAddress());
		}
		for (SymbolIterator it = symbols.getAllSymbols(true); it.hasNext();) {
			Address a = it.next().getAddress();
			if (a.isMemoryAddress()) {
				places.add(a);
			}
		}
		FunctionManager functions = currentProgram.getFunctionManager();
		for (Address a : places) {
			Data d = listing.getDataContaining(a);
			if (functions.getFunctionContaining(a) != null || (d != null && !d.getMinAddress().equals(a))) {
				continue;
			}
			String x = xml(e -> cb.getMappedSymbols(a, e));
			if (x.contains("<externrefsymbol")) {
				put("exref", a, x);
				put("extern", a, xml(e -> cb.getExternalRef(a, e)));
			}
			else if (!x.contains("<hole")) {
				put(x.contains("<labelsym") ? "label" : "data", a, x);
			}
		}
		// Undefined bytes: they get a symbol of their own where memory cannot be written.
		for (MemoryBlock b : currentProgram.getMemory().getBlocks()) {
			if (b.isWrite() || !b.isInitialized()) {
				continue;
			}
			for (AddressRange r : listing.getUndefinedRanges(new AddressSet(b.getStart(), b.getEnd()), false, monitor)) {
				put("undef", r.getMinAddress(), r.getMaxAddress().toString());
			}
		}
		String tracked = "";
		for (Function f : functions.getFunctions(true)) {
			entry = f.getEntryPoint();
			Address at = entry;
			cb.setFunction(null, currentProgram.getMinAddress(), null);
			put("callee", at, xml(e -> cb.getMappedSymbols(at, e)));
			cb.setFunction(f, at, null);
			put("own", at, xml(e -> cb.getMappedSymbols(at, e)));
			StringBuilder body = new StringBuilder();
			for (AddressRange r : f.getBody()) {
				body.append(body.length() > 0 ? " " : "").append(r.getMinAddress()).append("-").append(r.getMaxAddress());
			}
			put("body", at, body.toString());
			String c = xml(e -> cb.getComments(at, 15, e));
			if (c.contains("<comment ")) {
				put("comments", at, c);
			}
			String t = xml(e -> cb.getTrackedRegisters(at, e));
			String same = t.replaceFirst("<tracked_pointset[^>]*>", "");
			if (!same.equals(tracked)) {
				put("tracked", at, t);
				tracked = same;
			}
		}
		for (Instruction i : listing.getInstructions(true)) {
			Address a = i.getMinAddress();
			if (i.getFlowOverride() != FlowOverride.NONE) {
				put("flow", a, i.getFlowOverride().toString());
			}
			if (symbols.getPrimarySymbol(a) != null && functions.getFunctionAt(a) == null) {
				// Inside its own function a label goes without the function's name.
				Function f = functions.getFunctionContaining(a);
				cb.setFunction(f, f != null ? f.getEntryPoint() : currentProgram.getMinAddress(), null);
				put("name", a, cb.getCodeLabel(a));
			}
		}
		// What the decompiler may ask about texts: all data that has one.
		for (Data d : listing.getDefinedData(true)) {
			if (d.hasStringValue()) {
				DecompileCallback.StringData s = cb.getStringData(d.getMinAddress(), 2048, "char", 0);
				StringBuilder hex = new StringBuilder();
				if (s != null) {
					for (byte b : s.byteData) {
						hex.append(String.format("%02x", b));
					}
				}
				out.println("string\t" + d.getMinAddress() + "\t" + d.getDataType().getName() + "\t" + d.getLength() + "\t" + (s == null ? "-" : hex));
			}
		}
		Set<String> had = new HashSet<>();
		while (had.size() < wanted.size()) {
			for (String k : new ArrayList<>(wanted)) {
				if (had.add(k)) {
					int cut = k.lastIndexOf('|');
					String name = k.substring(0, cut).replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&");
					put("type", k, xml(e -> cb.getDataType(name, Long.parseUnsignedLong(k.substring(cut + 1), 16), e)));
				}
			}
		}
		for (Map.Entry<String, Long> i : List.copyOf(ids.entrySet())) {
			Object o = symbols.getSymbol(i.getValue()).getObject();
			if (o instanceof Namespace && !(o instanceof Function)) {
				put("path", i.getKey(), xml(e -> cb.getNamespacePath(i.getValue(), e)));
			}
		}
	}

	private static void push(StringBuilder b, Varnode v) {
		b.append(' ');
		if (v == null) {
			b.append('-');
			return;
		}
		b.append(v.getAddress().getAddressSpace().getName().charAt(0)).append(Long.toHexString(v.getOffset())).append(':').append(v.getSize());
	}

	// address, length, raw p-code: ops with ";" between, "opcode output inputs", places as first letter of the space, offset, size.
	private void pcode(Path file) throws Exception {
		try (PrintWriter w = new PrintWriter(new BufferedWriter(new FileWriter(file.toFile())))) {
			StringBuilder b = new StringBuilder();
			for (Instruction i : currentProgram.getListing().getInstructions(true)) {
				b.setLength(0);
				b.append(i.getMinAddress()).append('\t').append(i.getParsedLength()).append('\t').append(i).append('\t');
				PcodeOp[] ops = i.getPcode(false);
				for (int k = 0; k < ops.length; k++) {
					b.append(k > 0 ? ";" : "").append(ops[k].getOpcode());
					push(b, ops[k].getOutput());
					boolean memory = ops[k].getOpcode() == PcodeOp.LOAD || ops[k].getOpcode() == PcodeOp.STORE;
					for (int j = 0; j < ops[k].getNumInputs(); j++) {
						if (memory && j == 0) {
							b.append(' ').append(currentProgram.getAddressFactory().getAddressSpace((int) ops[k].getInput(0).getOffset()).getName());
						}
						else {
							push(b, ops[k].getInput(j));
						}
					}
				}
				w.println(b);
			}
		}
	}
}
