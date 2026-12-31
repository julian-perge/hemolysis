// Makes data that default.xbe does not have in a block of its own, and prints the names that Ghidra gives it. pkg/labels/labels_tests.blood expects
// these names. Run it with -readOnly on a copy of a project:
//   tools/bin/slot heavy analyzeHeadless FOLDER P -process default.xbe -readOnly -noanalysis -scriptPath apps/delink-tables/ghidra_scripts -postScript PlantedNames.java
//@category Hemolysis
import ghidra.app.script.GhidraScript;
import ghidra.app.util.SymbolPreference;
import ghidra.program.model.address.Address;
import ghidra.program.model.data.*;
import ghidra.program.model.symbol.*;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public class PlantedNames extends GhidraScript {
	private Address at(long offset) {
		return toAddr(0x10000000L + offset);
	}

	private void data(long offset, String bytes, DataType type) throws Exception {
		setBytes(at(offset), bytes.getBytes(StandardCharsets.ISO_8859_1));
		clearListing(at(offset), at(offset + bytes.length() - 1));
		currentProgram.getListing().createData(at(offset), type, bytes.length());
	}

	private void refer(long from, long to, RefType type) {
		Reference r = currentProgram.getReferenceManager().addMemoryReference(at(from), at(to), type, SourceType.ANALYSIS, 0);
		currentProgram.getReferenceManager().setPrimary(r, true);
	}

	/** Refer to a place from a byte that nothing else uses, and print the name of its symbol. */
	private long next = 0x8000;

	private void show(long offset) {
		refer(next++, offset, RefType.DATA);
		named(offset);
	}

	private void named(long offset) {
		Symbol s = currentProgram.getSymbolTable().getPrimarySymbol(at(offset));
		println(String.format("%x\t%s", offset, s.getName(true)));
	}

	private void preferred(long offset, String... names) throws Exception {
		for (String n : names) {
			createLabel(at(offset), n, n == names[0]);
		}
		println(String.format("%x\t%s\t%s", offset, Arrays.toString(names),
			SymbolPreference.MSVC.pick(Arrays.asList(currentProgram.getSymbolTable().getSymbols(at(offset)))).getName(true)));
	}

	private static String wide(String s) {
		return new String(s.getBytes(StandardCharsets.UTF_16LE), StandardCharsets.ISO_8859_1);
	}

	@Override
	public void run() throws Exception {
		currentProgram.getMemory().createInitializedBlock("planted", at(0), 0x10000, (byte) 0, monitor, false);
		DataType string = StringDataType.dataType, unicode = UnicodeDataType.dataType, chr = CharDataType.dataType;
		data(0x000, " a  b\0c\u00e9d\0", string);
		data(0x020, "abcdefghijklmnopqrstuvwxyz abcd efghijkl\0", string);
		data(0x060, "\0\0\0\0", string);
		data(0x070, wide("a b\u00e9c\0"), unicode);
		data(0x090, "x y\0", TerminatedStringDataType.dataType);
		data(0x0a0, wide("x y\0"), TerminatedUnicodeDataType.dataType);
		data(0x0b0, "A", chr);
		data(0x0b1, "\001", chr);
		data(0x0c0, "ab c\0defghijk\0", new ArrayDataType(chr, 14, 1));
		println("texts");
		for (long o : new long[] { 0, 4, 0x20, 0x20 + 27, 0x60, 0x62, 0x70, 0x72, 0x73, 0x90, 0xa0, 0xb0, 0xb1, 0xc0, 0xc1, 0xc4, 0xca }) {
			show(o);
		}
		createLabel(at(0x20), "text", true);
		named(0x20 + 27);

		println("types");
		StructureDataType pair = new StructureDataType("pair", 0);
		pair.add(new ArrayDataType(ByteDataType.dataType, 4, 1), "bytes", null);
		pair.add(DWordDataType.dataType, "count", null);
		data(0x100, "\0\0\0\0", DWordDataType.dataType);
		data(0x108, "\0\0\0\0", Undefined4DataType.dataType);
		data(0x110, "\0\0\0\0\0\0\0\0", pair);
		data(0x120, "\0\0\0\0\0\0\0\0\0\0\0\0\0\0\0\0", new ArrayDataType(pair, 2, 8));
		data(0x130, "\0\0\0\0\0\0\0\0\0\0\0\0\0\0\0\0", new ArrayDataType(Undefined1DataType.dataType, 16, 1));
		data(0x140, "\0\0\0\0\0\0\0\0", new ArrayDataType(new ArrayDataType(WordDataType.dataType, 2, 2), 2, 4));
		data(0x150, "\0\0\0\0\0\0\0\0", new ArrayDataType(new PointerDataType(DataType.DEFAULT), 2, 4));
		data(0x160, "\0\0\0\0", new ArrayDataType(DataType.DEFAULT, 4, 1));
		data(0x170, "\0\0\0\0", FloatDataType.dataType);
		for (long o : new long[] { 0x100, 0x102, 0x108, 0x10b, 0x110, 0x112, 0x114, 0x116, 0x120, 0x12b, 0x12e, 0x130, 0x13c, 0x140, 0x146, 0x147, 0x150, 0x154, 0x160,
			0x170 }) {
			show(o);
		}
		createLabel(at(0x120), "pairs", true);
		named(0x12b);

		println("pointers");
		DataType pointer = new PointerDataType(DataType.DEFAULT);
		for (long o = 0x200; o < 0x260; o += 4) {
			data(o, "\0\0\0\0", pointer);
		}
		data(0x300, "\0\0\0\0\0\0\0\0", pair);
		data(0x310, "\0\0\0\0", Undefined4DataType.dataType);
		data(0x320, "hi\0", string);
		data(0x330, "\0\0\0\0", new ArrayDataType(pointer, 1, 4));
		long[][] leads = { { 0x204, 0x204 }, { 0x208, 0x20c }, { 0x20c, 0x208 }, { 0x210, 0x214 }, { 0x214, 0x310 }, { 0x218, 0x311 }, { 0x21c, 0x305 }, { 0x220, 0x320 },
			{ 0x224, 0x340 }, { 0x228, 0x341 }, { 0x22c, 0x216 }, { 0x230, 0x330 }, { 0x330, 0x310 } };
		for (long[] l : leads) {
			refer(l[0], l[1], RefType.DATA);
		}
		createLabel(at(0x340), "there", currentProgram.getSymbolTable().createNameSpace(null, "some", SourceType.ANALYSIS), true, SourceType.ANALYSIS);
		for (long o : new long[] { 0x200, 0x204, 0x208, 0x210, 0x214, 0x218, 0x21c, 0x220, 0x224, 0x228, 0x22c, 0x230 }) {
			show(o);
		}

		println("uses");
		refer(next++, 0x401, RefType.DATA);
		refer(next++, 0x402, RefType.UNCONDITIONAL_JUMP);
		refer(next++, 0x402, RefType.READ);
		refer(next++, 0x403, RefType.CONDITIONAL_JUMP);
		refer(next++, 0x403, RefType.UNCONDITIONAL_CALL);
		refer(next++, 0x404, RefType.INDIRECTION);
		for (long o = 0x401; o < 0x405; o++) {
			named(o);
		}

		println("preferred");
		preferred(0x500, "a", "_a");
		preferred(0x501, "a1", "?b", "_a1");
		preferred(0x502, "?c", "_?c");
		preferred(0x503, "d", "_e");
	}
}
