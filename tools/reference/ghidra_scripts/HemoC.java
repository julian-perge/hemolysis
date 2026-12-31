// Writes the C of every function as ghidra-mcp's force_decompile gets it (ServiceUtils.createConfiguredDecompiler).
// Argument: <output dir>, which gets <address>.c
//@category Hemolysis
import java.nio.file.*;

import ghidra.app.decompiler.*;
import ghidra.app.script.GhidraScript;
import ghidra.program.model.listing.Function;

public class HemoC extends GhidraScript {
	@Override
	public void run() throws Exception {
		Path out = Path.of(getScriptArgs()[0]);
		DecompileOptions options = new DecompileOptions();
		options.grabFromProgram(currentProgram);
		DecompInterface decompiler = new DecompInterface();
		decompiler.setOptions(options);
		decompiler.setSimplificationStyle("decompile");
		decompiler.openProgram(currentProgram);
		int n = 0;
		for (Function f : currentProgram.getFunctionManager().getFunctions(true)) {
			DecompileResults r = decompiler.decompileFunction(f, 120, monitor);
			if (!r.decompileCompleted() || r.getDecompiledFunction() == null) {
				throw new IllegalStateException("no C for " + f.getEntryPoint() + ": " + r.getErrorMessage());
			}
			Files.writeString(out.resolve(f.getEntryPoint() + ".c"), r.getDecompiledFunction().getC());
			n++;
		}
		decompiler.dispose();
		println("C of " + n + " functions");
	}
}
