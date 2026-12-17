package es.caib.helium.flowable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.flowable.engine.RuntimeService;
import org.flowable.engine.runtime.ProcessInstance;

/**
 * Instàncies de procés d'un expedient: la principal (arrel) i tots els subprocessos cridats, a qualsevol nivell. Es
 * recorre amb la relació pare-fill que Flowable ja manté (superProcessInstanceId), sense els entity links.
 */
final class ArbreInstancies {

	private ArbreInstancies() {}

	/** Ids de les instàncies de l'arbre al qual pertany la instància indicada (buit si no existeix). */
	static Set<String> instancies(RuntimeService runtime, String processInstanceId) {
		Set<String> instancies = new LinkedHashSet<>();
		ProcessInstance pi = runtime.createProcessInstanceQuery().processInstanceId(processInstanceId).singleResult();
		if (pi == null) {
			return instancies;
		}
		String arrel = pi.getRootProcessInstanceId() != null ? pi.getRootProcessInstanceId() : pi.getId();
		Deque<String> pendents = new ArrayDeque<>(List.of(arrel, processInstanceId));
		while (!pendents.isEmpty()) {
			String id = pendents.pop();
			if (instancies.add(id)) {
				for (ProcessInstance sub : runtime.createProcessInstanceQuery().superProcessInstanceId(id).list()) {
					pendents.push(sub.getId());
				}
			}
		}
		return instancies;
	}
}
