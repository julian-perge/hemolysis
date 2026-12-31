// Writes the state of the program as text tables. Argument: <output dir>
//@category Hemolysis
import java.io.*;
import java.util.*;

import ghidra.app.script.GhidraScript;
import ghidra.program.model.address.*;
import ghidra.program.model.data.*;
import ghidra.program.model.listing.*;
import ghidra.program.model.mem.MemoryBlock;
import ghidra.program.model.symbol.*;

public class HemoTables extends GhidraScript {
	File dir;

	static String s(Object o) {
		return o == null ? "-" : o.toString().replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n").replace("\r", "\\r");
	}

	PrintWriter open(String name) throws IOException {
		return new PrintWriter(new BufferedWriter(new OutputStreamWriter(
			new FileOutputStream(new File(dir, name)), "UTF-8")));
	}

	static String row(Object... cols) {
		StringBuilder b = new StringBuilder();
		for (Object c : cols) {
			if (b.length() > 0) {
				b.append('\t');
			}
			b.append(s(c));
		}
		return b.toString();
	}

	static String set(AddressSetView v) {
		StringBuilder b = new StringBuilder();
		for (AddressRange r : v) {
			b.append(r.getMinAddress()).append('-').append(r.getMaxAddress()).append(',');
		}
		return b.toString();
	}

	void functions() throws Exception {
		try (PrintWriter out = open("functions.tsv"); PrintWriter vars = open("variables.tsv")) {
			List<Function> all = new ArrayList<>();
			for (Function f : currentProgram.getFunctionManager().getFunctions(true)) {
				all.add(f);
			}
			for (Function f : currentProgram.getFunctionManager().getExternalFunctions()) {
				all.add(f);
			}
			for (Function f : all) {
				Function t = f.getThunkedFunction(false);
				StackFrame sf = f.getStackFrame();
				List<String> tags = new ArrayList<>();
				for (FunctionTag tag : f.getTags()) {
					tags.add(tag.getName());
				}
				Collections.sort(tags);
				out.println(row(f.getEntryPoint(), f.getName(), f.getParentNamespace().getName(true),
					f.getSymbol().getSource(), set(f.getBody()), t == null ? null : t.getEntryPoint(),
					"noreturn=" + f.hasNoReturn(), "inline=" + f.isInline(), "fixup=" + f.getCallFixup(),
					"cc=" + f.getCallingConventionName(), "sigsrc=" + f.getSignatureSource(),
					"varargs=" + f.hasVarArgs(), "custom=" + f.hasCustomVariableStorage(),
					"purge=" + f.getStackPurgeSize(),
					"frame=" + sf.getFrameSize() + "/" + sf.getLocalSize() + "/" + sf.getParameterOffset() + "/" + sf.getReturnAddressOffset(),
					f.getPrototypeString(true, true), String.join(",", tags)));
				Function base = t == null ? f : f.getThunkedFunction(true);
				if (base == f) {
					for (Variable v : f.getAllVariables()) {
						vars.println(row(f.getEntryPoint(), v instanceof Parameter ? "param" : "local", v.getName(),
							v.getDataType().getPathName(), v.getVariableStorage(), v.getFirstUseOffset(), v.getSource(), v.getComment()));
					}
				}
			}
		}
	}

	void listing() throws Exception {
		Listing l = currentProgram.getListing();
		try (PrintWriter out = open("instructions.tsv")) {
			for (Instruction i : l.getInstructions(true)) {
				out.println(row(i.getMinAddress(), i.getParsedLength(), i.toString(), i.getFlowOverride(),
					"ft=" + (i.isFallThroughOverridden() ? s(i.getFallThrough()) : "."),
					"len=" + (i.isLengthOverridden() ? i.getLength() : ".")));
			}
		}
		try (PrintWriter out = open("data.tsv"); PrintWriter str = open("strings.tsv")) {
			for (Data d : l.getDefinedData(true)) {
				out.println(row(d.getMinAddress(), d.getLength(), d.getDataType().getPathName()));
				if (d.hasStringValue()) {
					str.println(row(d.getMinAddress(), d.getLength(), d.getDataType().getName(), d.getValue()));
				}
			}
		}
		try (PrintWriter out = open("comments.tsv")) {
			for (CodeUnit cu : l.getCommentCodeUnitIterator(CommentType.EOL, currentProgram.getMemory())) {
				comments(out, cu);
			}
			for (CommentType t : CommentType.values()) {
				if (t != CommentType.EOL) {
					AddressIterator it = l.getCommentAddressIterator(t, currentProgram.getMemory(), true);
					while (it.hasNext()) {
						Address a = it.next();
						out.println(row(a, t, l.getComment(t, a)));
					}
				}
			}
		}
	}

	void comments(PrintWriter out, CodeUnit cu) {
		out.println(row(cu.getMinAddress(), CommentType.EOL, cu.getComment(CommentType.EOL)));
	}

	void references() throws Exception {
		ReferenceManager rm = currentProgram.getReferenceManager();
		try (PrintWriter out = open("references.tsv")) {
			AddressSet all = new AddressSet(currentProgram.getMemory());
			AddressIterator it = rm.getReferenceSourceIterator(all, true);
			while (it.hasNext()) {
				List<String> rows = new ArrayList<>();
				for (Reference r : rm.getReferencesFrom(it.next())) {
					rows.add(row(r.getFromAddress(), r.getToAddress(), r.getOperandIndex(), r.getReferenceType(),
						r.getSource(), r.isPrimary() ? "primary" : "-",
						r.isOffsetReference() ? "offset=" + ((OffsetReference) r).getOffset() : r.isShiftedReference() ? "shift" : "-"));
				}
				Collections.sort(rows);
				for (String r : rows) {
					out.println(r);
				}
			}
		}
	}

	void symbols() throws Exception {
		SymbolTable st = currentProgram.getSymbolTable();
		List<String> rows = new ArrayList<>();
		for (Symbol y : st.getAllSymbols(false)) {
			if (y.getSymbolType() == SymbolType.PARAMETER || y.getSymbolType() == SymbolType.LOCAL_VAR) {
				continue;
			}
			rows.add(row(y.getAddress(), y.getName(), y.getParentNamespace().getName(true), y.getSymbolType(),
				y.getSource(), y.isPrimary() ? "primary" : "-", y.isExternalEntryPoint() ? "entry" : "-"));
		}
		Collections.sort(rows);
		try (PrintWriter out = open("symbols.tsv")) {
			for (String r : rows) {
				out.println(r);
			}
		}
	}

	void misc() throws Exception {
		List<String> rows = new ArrayList<>();
		Iterator<Bookmark> it = currentProgram.getBookmarkManager().getBookmarksIterator();
		while (it.hasNext()) {
			Bookmark b = it.next();
			rows.add(row(b.getAddress(), b.getTypeString(), b.getCategory(), b.getComment()));
		}
		Collections.sort(rows);
		try (PrintWriter out = open("bookmarks.tsv")) {
			for (String r : rows) {
				out.println(r);
			}
		}
		try (PrintWriter out = open("blocks.tsv")) {
			for (MemoryBlock b : currentProgram.getMemory().getBlocks()) {
				out.println(row(b.getName(), b.getStart(), b.getEnd(), b.getSize(), (b.isRead() ? "r" : "-") + (b.isWrite() ? "w" : "-") + (b.isExecute() ? "x" : "-"), b.isInitialized()));
			}
		}
		rows.clear();
		Iterator<DataType> types = currentProgram.getDataTypeManager().getAllDataTypes();
		while (types.hasNext()) {
			DataType t = types.next();
			rows.add(row(t.getPathName(), t.getClass().getSimpleName(), t.getLength(), t.getSourceArchive() == null ? null : t.getSourceArchive().getName(), t));
		}
		Collections.sort(rows);
		try (PrintWriter out = open("types.tsv")) {
			for (String r : rows) {
				out.println(r);
			}
		}
		try (PrintWriter out = open("externals.tsv")) {
			ExternalManager em = currentProgram.getExternalManager();
			for (String lib : em.getExternalLibraryNames()) {
				ExternalLocationIterator ei = em.getExternalLocations(lib);
				while (ei.hasNext()) {
					ExternalLocation e = ei.next();
					out.println(row(lib, e.getLabel(), e.getAddress(), e.getExternalSpaceAddress(), e.isFunction(), e.getSource()));
				}
			}
		}
	}

	@Override
	public void run() throws Exception {
		dir = new File(getScriptArgs()[0]);
		functions();
		listing();
		references();
		symbols();
		misc();
		println("tables in " + dir);
	}
}
