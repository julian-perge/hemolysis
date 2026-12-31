// Post-script on a copy of the finished project, with -readOnly. Arguments: a file, first and last address of code, addresses of instructions.
// Runs Ghidra's analyses of constants and of plain numbers again on the functions of these instructions, once as the program is and once without that code.
// Writes the references of the instructions that Ghidra makes only without it:
//   from, to, operand, type, "constant" or "number"
// $HEMO_REF/c7/without.tsv is for 0001fbe5 0001fc11 00111a77 00257249.
//@category Hemolysis
import java.io.PrintWriter;
import java.util.*;

import ghidra.app.plugin.core.analysis.*;
import ghidra.app.script.GhidraScript;
import ghidra.app.util.importer.MessageLog;
import ghidra.program.model.address.AddressSetView;
import ghidra.program.model.listing.Instruction;
import ghidra.program.model.symbol.Reference;

public class HemoWithout extends GhidraScript {
	private void add(Instruction i, String by, Map<String, String> rows) {
		for (Reference r : i.getReferencesFrom()) {
			rows.putIfAbsent(r.getFromAddress() + "\t" + r.getToAddress() + "\t" + r.getOperandIndex() + "\t" + r.getReferenceType(), by);
		}
	}

	private Map<String, String> again(String[] args) throws Exception {
		Map<String, String> rows = new LinkedHashMap<>();
		for (int n = 3; n < args.length; n++) {
			Instruction i = getInstructionAt(toAddr(args[n]));
			AddressSetView body = getFunctionContaining(i.getMinAddress()).getBody();
			for (Reference r : i.getReferencesFrom()) {
				currentProgram.getReferenceManager().delete(r);
			}
			X86Analyzer constants = new X86Analyzer();
			constants.canAnalyze(currentProgram);
			constants.added(currentProgram, body, monitor, new MessageLog());
			add(i, "constant", rows);
			new ScalarOperandAnalyzer().added(currentProgram, body, monitor, new MessageLog());
			add(i, "number", rows);
		}
		return rows;
	}

	@Override
	public void run() throws Exception {
		String[] args = getScriptArgs();
		Set<String> with = again(args).keySet();
		clearListing(toAddr(args[1]), toAddr(args[2]));
		Map<String, String> without = again(args);
		without.keySet().removeAll(with);
		try (PrintWriter out = new PrintWriter(args[0], "UTF-8")) {
			without.forEach((row, by) -> out.print(row + "\t" + by + "\n"));
		}
	}
}
