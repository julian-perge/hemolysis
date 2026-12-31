// Runs three of Ghidra's own analyses once more, on the finished program. Where one gives another answer now, the answer in ref/m0 is due to the
// moment at which Ghidra worked it out, and not to a rule. See "dev reference again".
// Argument: <output file>. Its rows, with tabs between:
//   switch  address  places as TARGET:VALUE      what the decompiler says about a jump, asked as DecompilerSwitchAnalyzer does
//   flow    address  before  after               the override of a thunk's jump, taken away and then left to SharedReturnAnalysisCmd
//   purge   address  before  after               the purge of a function, if it is another one now. FunctionPurgeAnalysisCmd works it out anew for all
//                                                functions, and goes over them until it finds no more. 2147483647 is unknown
//@category Hemolysis
import java.io.PrintWriter;
import java.util.*;

import ghidra.app.cmd.analysis.SharedReturnAnalysisCmd;
import ghidra.app.cmd.function.FunctionPurgeAnalysisCmd;
import ghidra.app.decompiler.*;
import ghidra.app.plugin.core.analysis.SwitchAnalysisDecompileConfigurer;
import ghidra.app.script.GhidraScript;
import ghidra.program.model.address.*;
import ghidra.program.model.listing.*;
import ghidra.program.model.pcode.JumpTable;

public class HemoAgain extends GhidraScript {
	private PrintWriter out;

	@Override
	public void run() throws Exception {
		out = new PrintWriter(getScriptArgs()[0], "UTF-8");
		switches();
		flows();
		purges();
		out.close();
	}

	private void switches() throws Exception {
		Set<Function> asked = new LinkedHashSet<>();
		for (Instruction i : currentProgram.getListing().getInstructions(true)) {
			if (i.getFlowType().isJump() && i.getFlowType().isComputed()) {
				Function f = getFunctionContaining(i.getMinAddress());
				if (f != null && !f.isThunk()) {
					asked.add(f);
				}
			}
		}
		DecompInterface decompiler = new DecompInterface();
		new SwitchAnalysisDecompileConfigurer(currentProgram).configure(decompiler);
		decompiler.openProgram(currentProgram);
		for (Function f : asked) {
			DecompileResults r = decompiler.decompileFunction(f, 120, monitor);
			if (r.getHighFunction() == null) {
				throw new IllegalStateException("no answer for " + f.getEntryPoint() + ": " + r.getErrorMessage());
			}
			for (JumpTable t : r.getHighFunction().getJumpTables()) {
				StringBuilder places = new StringBuilder();
				Address[] to = t.getCases();
				Integer[] values = t.getLabelValues();
				for (int k = 0; k < to.length; k++) {
					places.append(k == 0 ? "" : " ").append(to[k]).append(":").append(k < values.length ? Integer.toHexString(values[k]) : "default");
				}
				out.println("switch\t" + t.getSwitchAddress() + "\t" + places);
			}
		}
		decompiler.dispose();
	}

	private void flows() throws Exception {
		Map<Instruction, FlowOverride> before = new LinkedHashMap<>();
		for (Function f : currentProgram.getFunctionManager().getFunctions(true)) {
			Instruction i = getInstructionAt(f.getEntryPoint());
			if (i != null && i.getFlowOverride() != FlowOverride.NONE) {
				before.put(i, i.getFlowOverride());
				i.setFlowOverride(FlowOverride.NONE);
			}
		}
		new SharedReturnAnalysisCmd(currentProgram.getMemory(), false, false).applyTo(currentProgram, monitor);
		for (Instruction i : before.keySet()) {
			out.println("flow\t" + i.getMinAddress() + "\t" + before.get(i) + "\t" + i.getFlowOverride());
		}
	}

	private void purges() throws Exception {
		SortedMap<Address, Integer> before = new TreeMap<>();
		for (Function f : currentProgram.getFunctionManager().getFunctions(true)) {
			if (!f.isThunk()) {
				before.put(f.getEntryPoint(), f.getStackPurgeSize());
				f.setStackPurgeSize(Function.UNKNOWN_STACK_DEPTH_CHANGE);
			}
		}
		Set<Address> unknown = new TreeSet<>(before.keySet());
		for (int left = -1; left != unknown.size();) {
			left = unknown.size();
			AddressSet entries = new AddressSet();
			unknown.forEach(a -> entries.add(a));
			new FunctionPurgeAnalysisCmd(entries).applyTo(currentProgram, monitor);
			unknown.removeIf(a -> getFunctionAt(a).getStackPurgeSize() != Function.UNKNOWN_STACK_DEPTH_CHANGE);
			println("purges still unknown: " + unknown.size());
		}
		for (Address a : before.keySet()) {
			int after = getFunctionAt(a).getStackPurgeSize();
			if (after != before.get(a)) {
				out.println("purge\t" + a + "\t" + before.get(a) + "\t" + after);
			}
		}
	}
}
