package es.caib.helium.intellij;

import java.util.Arrays;

import com.intellij.ide.highlighter.ArchiveFileType;
import com.intellij.ide.util.projectWizard.ModuleBuilder;
import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.DefaultActionGroup;
import com.intellij.openapi.fileTypes.FileTypeManager;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

/** El plugin registra l'exportació a .hpar i el projecte de tipus d'expedient. */
public class RegistreExportacioTest extends BasePlatformTestCase {

	public void testLAccioDExportarEsAlMenuDelProjecteIAEines() {
		ActionManager accions = ActionManager.getInstance();
		assertInstanceOf(accions.getAction("HeliumBpmn.ExportarHpar"), ExportarHparAction.class);
		for (String grup : new String[] {"ProjectViewPopupMenu", "ToolsMenu"}) {
			DefaultActionGroup menu = (DefaultActionGroup) accions.getAction(grup);
			assertTrue(grup, Arrays.stream(menu.getChildActionsOrStubs())
					.anyMatch(accio -> "HeliumBpmn.ExportarHpar".equals(accions.getId(accio))));
		}
	}

	public void testElsPaquetsHparSonArxius() {
		assertSame(ArchiveFileType.INSTANCE, FileTypeManager.getInstance().getFileTypeByExtension(PaquetHpar.EXTENSIO));
	}

	public void testHiHaElProjecteDeTipusDExpedient() {
		assertTrue(ModuleBuilder.getAllBuilders().stream().anyMatch(b -> b instanceof TipusExpedientModuleBuilder));
	}

}
