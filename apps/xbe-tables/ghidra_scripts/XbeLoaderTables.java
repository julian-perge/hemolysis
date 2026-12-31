//Writes what HemoTables.java leaves out of a program that only the loader of ghidra-xbe has seen. Argument: the output folder.
//  kernel.tsv, xtlid.tsv   the two tables of names inside the extension
//  loader/symbols.tsv      in the form of HemoTables.java, and with the labels that Ghidra shows only because something refers to them
//  xtlid/symbols.tsv       the same after the XTLID analyzer of the extension
//@category Hemolysis
import java.io.File;
import java.io.PrintWriter;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import ghidra.app.script.GhidraScript;
import ghidra.app.util.importer.MessageLog;
import ghidra.program.model.symbol.Symbol;

public class XbeLoaderTables extends GhidraScript {
	@Override
	public void run() throws Exception {
		File dir = new File(getScriptArgs()[0]);
		Field exports = xbeloader.XbeLoader.class.getDeclaredField("kernelExports");
		exports.setAccessible(true);
		String[] kernel = (String[]) exports.get(null);
		try (PrintWriter out = new PrintWriter(new File(dir, "kernel.tsv"))) {
			for (int i = 0; i < kernel.length; i++) {
				out.println(i + "\t" + kernel[i]);
			}
		}
		try (PrintWriter out = new PrintWriter(new File(dir, "xtlid.tsv"))) {
			for (Map.Entry<Long, String[]> e : new TreeMap<>(xbeloader.XbeXtlidDb.xtlids).entrySet()) {
				out.println(Long.toHexString(e.getKey()) + "\t" + e.getValue()[0] + "\t" + e.getValue()[1]);
			}
		}
		symbols(new File(dir, "loader"));
		MessageLog log = new MessageLog();
		boolean ok = new xbeloader.XbeXtlidAnalyzer().added(currentProgram, currentProgram.getMemory(), monitor, log);
		println("XTLID analyzer: " + ok + " [" + log + "]");
		symbols(new File(dir, "xtlid"));
	}

	void symbols(File dir) throws Exception {
		TreeSet<String> rows = new TreeSet<>();
		addAll(rows, true);
		addAll(rows, false);
		dir.mkdirs();
		try (PrintWriter out = new PrintWriter(new File(dir, "symbols.tsv"))) {
			for (String r : rows) {
				out.println(r);
			}
		}
	}

	void addAll(TreeSet<String> rows, boolean dynamic) {
		for (Symbol y : currentProgram.getSymbolTable().getAllSymbols(dynamic)) {
			rows.add(String.join("\t", y.getAddress().toString(), y.getName(), y.getParentNamespace().getName(true),
				y.getSymbolType().toString(), y.getSource().toString(), y.isPrimary() ? "primary" : "-", y.isExternalEntryPoint() ? "entry" : "-"));
		}
	}
}
