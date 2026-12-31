// Pre-script. Argument: a file. Writes there in which order Ghidra's analysis makes and removes code, functions and references, one line for each:
//   task <analyzer>                 what follows is the work of this analyzer
//   code <first> <last> <type>      <type> is that of data, and "-" for instructions
//   clear <first> <last>
//   function <entry> <body>, unfunction <entry>, body <entry> <body>
//   ref <from> <to> <operand> <type> <source>, unref <from> <to> <operand>
// Ghidra tells this a moment later, so a type or a body can be the one that came soon after. The addresses are right.
//@category Hemolysis
import java.io.*;
import java.lang.reflect.Field;
import java.util.ConcurrentModificationException;

import ghidra.app.plugin.core.analysis.AutoAnalysisManager;
import ghidra.app.script.GhidraScript;
import ghidra.framework.cmd.BackgroundCommand;
import ghidra.framework.model.*;
import ghidra.program.model.address.AddressRange;
import ghidra.program.model.listing.Data;
import ghidra.program.model.listing.Function;
import ghidra.program.model.listing.Program;
import ghidra.program.model.symbol.*;
import ghidra.program.util.*;
import ghidra.util.datastruct.PriorityQueue;

public class HemoOrder extends GhidraScript {
	static class Log implements DomainObjectListener {
		final PrintWriter out;

		Log(PrintWriter out) {
			this.out = out;
		}

		static String type(Object unit) {
			try {
				return unit instanceof Data d ? d.getDataType().getName() : "-";
			}
			catch (ConcurrentModificationException e) {
				return "gone";
			}
		}

		static String body(Object function) {
			StringBuilder b = new StringBuilder();
			if (function instanceof Function f) {
				for (AddressRange r : f.getBody()) {
					b.append(r.getMinAddress()).append('-').append(r.getMaxAddress()).append(',');
				}
			}
			return b.toString();
		}

		@Override
		public synchronized void domainObjectChanged(DomainObjectChangedEvent e) {
			for (DomainObjectChangeRecord r : e) {
				if (!(r instanceof ProgramChangeRecord p) || !(r.getEventType() instanceof ProgramEvent type)) {
					if (r.getEventType() == DomainObjectEvent.RESTORED) {
						out.println("lost events");
					}
					continue;
				}
				switch (type) {
					case CODE_ADDED -> out.println("code\t" + p.getStart() + "\t" + p.getEnd() + "\t" + type(p.getNewValue()));
					case CODE_REMOVED -> out.println("clear\t" + p.getStart() + "\t" + p.getEnd());
					case FUNCTION_ADDED -> out.println("function\t" + p.getStart() + "\t" + body(p.getObject()));
					case FUNCTION_BODY_CHANGED -> out.println("body\t" + p.getStart() + "\t" + body(p.getObject()));
					case FUNCTION_REMOVED -> out.println("unfunction\t" + p.getStart());
					case REFERENCE_ADDED -> {
						Reference x = (Reference) p.getNewValue();
						out.println("ref\t" + x.getFromAddress() + "\t" + x.getToAddress() + "\t" + x.getOperandIndex() + "\t" +
							x.getReferenceType() + "\t" + x.getSource());
					}
					case REFERENCE_REMOVED -> {
						Reference x = (Reference) p.getOldValue();
						out.println("unref\t" + x.getFromAddress() + "\t" + x.getToAddress() + "\t" + x.getOperandIndex());
					}
					default -> {
					}
				}
			}
			out.flush();
		}
	}

	static class Queue extends PriorityQueue<BackgroundCommand<Program>> {
		final Log log; // Ghidra itself holds its listeners only weakly
		final Program program;

		Queue(Log log, Program program) {
			this.log = log;
			this.program = program;
		}

		@Override
		public BackgroundCommand<Program> removeFirst() {
			BackgroundCommand<Program> cmd = super.removeFirst();
			program.flushEvents();
			log.out.println("task\t" + cmd.getName());
			log.out.flush();
			return cmd;
		}
	}

	@Override
	public void run() throws Exception {
		PrintWriter out = new PrintWriter(new BufferedWriter(new FileWriter(getScriptArgs()[0])));
		Log log = new Log(out);
		currentProgram.addListener(log);
		AutoAnalysisManager manager = AutoAnalysisManager.getAnalysisManager(currentProgram);
		Field field = AutoAnalysisManager.class.getDeclaredField("queue");
		field.setAccessible(true);
		@SuppressWarnings("unchecked")
		PriorityQueue<BackgroundCommand<Program>> old = (PriorityQueue<BackgroundCommand<Program>>) field.get(manager);
		Queue queue = new Queue(log, currentProgram);
		while (!old.isEmpty()) {
			int priority = old.getFirstPriority();
			queue.add(old.removeFirst(), priority);
		}
		field.set(manager, queue);
	}
}
