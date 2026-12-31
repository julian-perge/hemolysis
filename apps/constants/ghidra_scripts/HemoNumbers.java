// Post-script. Argument: a file. Runs Ghidra's analysis of plain numbers, Scalar Operand References, on all code and writes each reference that this adds:
//   from, to, operand, type
//@category Hemolysis
import java.io.*;
import java.util.*;

import ghidra.app.plugin.core.analysis.ScalarOperandAnalyzer;
import ghidra.app.script.GhidraScript;
import ghidra.app.util.importer.MessageLog;
import ghidra.program.model.listing.Instruction;
import ghidra.program.model.symbol.Reference;

public class HemoNumbers extends GhidraScript {
	private Set<String> references() {
		Set<String> rows = new LinkedHashSet<>();
		for (Instruction i : currentProgram.getListing().getInstructions(true)) {
			for (Reference r : i.getReferencesFrom()) {
				rows.add(r.getFromAddress() + "\t" + r.getToAddress() + "\t" + r.getOperandIndex() + "\t" + r.getReferenceType());
			}
		}
		return rows;
	}

	@Override
	public void run() throws Exception {
		Set<String> before = references();
		new ScalarOperandAnalyzer().added(currentProgram, currentProgram.getMemory(), monitor, new MessageLog());
		Set<String> after = references();
		if (!after.containsAll(before)) {
			throw new IllegalStateException("the analysis removed references");
		}
		after.removeAll(before);
		try (PrintWriter out = new PrintWriter(getScriptArgs()[0])) {
			after.forEach(row -> out.print(row + "\n"));
		}
	}
}
