// Runs Ghidra's analysis of the stack again on the finished program. What it says then is what follows from the program, and not from the moment at which
// Ghidra looked at a function. See "dev reference again".
// Argument: <output folder>. It gets
//   again.tsv       the rows that are new ("+") or gone ("-") when the analysis looks at every function once more
//   settled/        references.tsv and variables.tsv, as HemoTables.java writes them but only what lies on the stack, when the analysis starts from nothing and
//                   FunctionPurgeAnalysisCmd has worked out the purge of all functions before, over and over until it finds no more
//@category Hemolysis
import java.io.File;
import java.io.PrintWriter;
import java.util.*;

import ghidra.app.cmd.function.FunctionPurgeAnalysisCmd;
import ghidra.app.cmd.function.NewFunctionStackAnalysisCmd;
import ghidra.app.script.GhidraScript;
import ghidra.program.model.address.*;
import ghidra.program.model.listing.*;
import ghidra.program.model.symbol.*;

public class HemoStackAgain extends GhidraScript {
	private final Set<Address> entries = new TreeSet<>();

	@Override
	public void run() throws Exception {
		for (Function f : currentProgram.getFunctionManager().getFunctions(true)) {
			if (!f.isThunk()) {
				entries.add(f.getEntryPoint());
			}
		}
		Set<String> references = references(), variables = variables();
		analyze();
		try (PrintWriter out = new PrintWriter(getScriptArgs()[0] + "/again.tsv", "UTF-8")) {
			changes(out, "references", references, references());
			changes(out, "variables", variables, variables());
		}

		settlePurges();
		for (Reference r : stackReferences()) {
			currentProgram.getReferenceManager().delete(r);
		}
		for (Address a : entries) {
			for (Variable v : getFunctionAt(a).getLocalVariables()) {
				getFunctionAt(a).removeVariable(v);
			}
		}
		if (!references().isEmpty()) {
			throw new IllegalStateException("there are still references to the stack");
		}
		analyze();
		new File(getScriptArgs()[0], "settled").mkdirs();
		write("references", references());
		write("variables", variables());
	}

	private void analyze() {
		for (Address a : entries) {
			new NewFunctionStackAnalysisCmd(new AddressSet(a, a), false, true, true).applyTo(currentProgram, monitor);
		}
	}

	private void settlePurges() {
		for (Address a : entries) {
			getFunctionAt(a).setStackPurgeSize(Function.UNKNOWN_STACK_DEPTH_CHANGE);
		}
		Set<Address> unknown = new TreeSet<>(entries);
		for (int left = -1; left != unknown.size();) {
			left = unknown.size();
			AddressSet set = new AddressSet();
			unknown.forEach(a -> set.add(a));
			new FunctionPurgeAnalysisCmd(set).applyTo(currentProgram, monitor);
			unknown.removeIf(a -> getFunctionAt(a).getStackPurgeSize() != Function.UNKNOWN_STACK_DEPTH_CHANGE);
		}
	}

	private List<Reference> stackReferences() {
		List<Reference> out = new ArrayList<>();
		for (Instruction i : currentProgram.getListing().getInstructions(true)) {
			for (Reference r : i.getReferencesFrom()) {
				if (r.isStackReference()) {
					out.add(r);
				}
			}
		}
		return out;
	}

	private Set<String> references() {
		Set<String> out = new TreeSet<>();
		for (Reference r : stackReferences()) {
			out.add(r.getFromAddress() + "\t" + r.getToAddress() + "\t" + r.getOperandIndex() + "\t" + r.getReferenceType() + "\t" + r.getSource() + "\t" +
				(r.isPrimary() ? "primary" : "-") + "\t-");
		}
		return out;
	}

	private Set<String> variables() {
		Set<String> out = new TreeSet<>();
		for (Address a : entries) {
			for (Variable v : getFunctionAt(a).getAllVariables()) {
				out.add(a + "\t" + (v instanceof Parameter ? "param" : "local") + "\t" + v.getName() + "\t" + v.getDataType().getPathName() + "\t" + v.getVariableStorage() + "\t" +
					v.getFirstUseOffset() + "\t" + v.getSource() + "\t-");
			}
		}
		return out;
	}

	private void changes(PrintWriter out, String table, Set<String> before, Set<String> after) {
		for (String row : after) {
			if (!before.contains(row)) {
				out.println("+\t" + table + "\t" + row);
			}
		}
		for (String row : before) {
			if (!after.contains(row)) {
				out.println("-\t" + table + "\t" + row);
			}
		}
	}

	private void write(String table, Set<String> rows) throws Exception {
		try (PrintWriter out = new PrintWriter(getScriptArgs()[0] + "/settled/" + table + ".tsv", "UTF-8")) {
			rows.forEach(out::println);
		}
	}
}
