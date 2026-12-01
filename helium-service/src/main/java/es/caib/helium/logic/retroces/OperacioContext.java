package es.caib.helium.logic.retroces;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Operacions sobre expedients de la transacció actual. Es lliga a la transacció com a recurs de
 * {@link TransactionSynchronizationManager}: en confirmar-la s'escriuen l'auditoria i la informació de retrocés, i si
 * es desfà s'enregistra l'intent fallit en una transacció nova. Una transacció niada (REQUIRES_NEW) té el seu propi
 * context.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
class OperacioContext implements TransactionSynchronization {

	private static final Object CLAU = OperacioContext.class.getName();

	private final RetrocesHelper helper;
	private final Map<Long, OperacioExpedient> operacions = new LinkedHashMap<>();
	/** S'està escrivint (o ja s'ha escrit): els canvis que arribin ara no es capturen. */
	private boolean tancat;

	private OperacioContext(RetrocesHelper helper) {
		this.helper = helper;
	}

	/** Context de la transacció actual, o null si no n'hi ha cap (o no hi ha transacció). */
	static OperacioContext actual() {
		if (!TransactionSynchronizationManager.isSynchronizationActive()) {
			return null;
		}
		return (OperacioContext) TransactionSynchronizationManager.getResource(CLAU);
	}

	/** Context de la transacció actual, que es crea si no n'hi ha. Null si no hi ha transacció. */
	static OperacioContext obtenir(RetrocesHelper helper) {
		if (!TransactionSynchronizationManager.isSynchronizationActive()
				|| TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
			return null;
		}
		OperacioContext context = (OperacioContext) TransactionSynchronizationManager.getResource(CLAU);
		if (context == null) {
			context = new OperacioContext(helper);
			TransactionSynchronizationManager.bindResource(CLAU, context);
			TransactionSynchronizationManager.registerSynchronization(context);
		}
		return context;
	}

	Map<Long, OperacioExpedient> getOperacions() {
		return operacions;
	}

	boolean isTancat() {
		return tancat;
	}

	@Override
	public void suspend() {
		TransactionSynchronizationManager.unbindResourceIfPossible(CLAU);
	}

	@Override
	public void resume() {
		TransactionSynchronizationManager.bindResource(CLAU, this);
	}

	@Override
	public void beforeCommit(boolean readOnly) {
		if (readOnly || tancat) {
			return;
		}
		tancat = true;
		helper.tancar(this);
	}

	@Override
	public void afterCompletion(int status) {
		tancat = true;
		TransactionSynchronizationManager.unbindResourceIfPossible(CLAU);
		if (status == STATUS_ROLLED_BACK) {
			helper.registrarErrors(this);
		}
	}

}
