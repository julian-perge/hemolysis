// The cases of the switches at 0025093f and 00250a5b share their code, and Ghidra picks at random which of the two gives the
// primary label. This makes it the one of the lowest switch address, as it is at the other 20 places that several switches share.
//@category Hemolysis
import ghidra.app.script.GhidraScript;
import ghidra.program.model.address.Address;
import ghidra.program.model.symbol.Symbol;

public class HemoSwitchLabels extends GhidraScript {
	private static final String[] PLACES = { "00250946", "0025096d", "00250999", "002509a0", "002509a7", "002509ae", "002509bc", "002509c3", "002509ca" };

	@Override
	public void run() throws Exception {
		int changed = 0;
		for (String place : PLACES) {
			Address a = toAddr(place);
			Symbol lowest = null;
			for (Symbol s : currentProgram.getSymbolTable().getSymbols(a)) {
				String of = s.getParentNamespace().getName();
				if (of.startsWith("switchD_") && (lowest == null || of.compareTo(lowest.getParentNamespace().getName()) < 0)) {
					lowest = s;
				}
			}
			if (lowest == null) {
				throw new IllegalStateException("no switch label at " + a);
			}
			if (!lowest.isPrimary()) {
				if (!lowest.setPrimary()) {
					throw new IllegalStateException("cannot make the label primary at " + a);
				}
				changed++;
			}
		}
		println("primary switch labels changed: " + changed);
	}
}
