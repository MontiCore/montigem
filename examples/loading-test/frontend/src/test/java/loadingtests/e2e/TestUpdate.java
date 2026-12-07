package loadingtests.e2e;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.LoadState;
import loadingtests.test_infrastructure.AbstractLoadingTestsE2ETest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static loadingtests.e2e.E2EUtil.createDummyData;
import static loadingtests.e2e.E2EUtil.waitUntilLoaded;
import static loadingtests.e2e.E2EUtil.isLoadedPersonFunction;
import static umlp.test_rte.playwright.ComponentKind.GemButton;
import static umlp.test_rte.playwright.ComponentKind.GemText;
import static umlp.test_rte.playwright.ComponentKind.GemTextInput;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

public class TestUpdate extends AbstractLoadingTestsE2ETest {

  private List<Long> personGemIds;
  private List<Long> animalGemIds;
  private List<Long> foodGemIds;

  @BeforeEach
  void init(Page page) {
    this.personGemIds= new ArrayList<>();
    this.animalGemIds= new ArrayList<>();
    this.foodGemIds= new ArrayList<>();
    createDummyData(this.personGemIds, this.animalGemIds, this.foodGemIds);
    page.onConsoleMessage(cm -> System.out.println("[BROWSER] " + cm.text()));
  }

  @Test
  void testUpdateOnOnePage(Page page) {
    navAndWait(page, "/test_update_after_build/one_page/PersonsAndBuilderInOnePage"); //go to page we want to test
    // We need this to ensure that all Client Request were answered from the Backend
    testUpdateFunctionality(page);
  }

  @Test
  void testUpdateOnPersonsInBuilderPage(Page page) {
    navAndWait(page, "/test_update_after_build/composed_in_builder_page/PersonsInBuilderPage"); //go to page we want to test
    testUpdateFunctionality(page);
  }

  @Test
  void testUpdateOnBuilderInPersonsPage(Page page) {
    navAndWait(page, "/test_update_after_build/composed_in_persons_page/BuilderInPersonsPage"); //go to page we want to test
    testUpdateFunctionality(page);
  }

  @Test
  void testUpdateOnComposedPage(Page page) {
    navAndWait(page, "/test_update_after_build/composed/ComposedPersonsAndBuilder"); //go to page we want to test
    testUpdateFunctionality(page);
  }

  @Test
  void testHwcUpdateBug(Page page) {
    navAndWait(page, "/test_update_withhwc/HwcUpdate");
    waitForAngular(page);

    // Initial value
    assertThat(page.locator(GemText.selector())).hasText("Counter is: 0");

    // Click increment
    page.locator(GemButton.selector()).click();
    waitForAngular(page);

    // The text should update to "Counter is: 1". 
    // Currently, it is expected to FAIL (stay at "Counter is: 0").
    assertThat(page.locator(GemText.selector())).hasText("Counter is: 1");
  }

  protected void testUpdateFunctionality(Page page) {
    // We need this to ensure that all Client Request were answered from the Backend
    page.waitForLoadState(LoadState.NETWORKIDLE);
    waitForAngular(page);

    waitUntilLoaded(page, isLoadedPersonFunction, personGemIds);

    // Assert that all person names are displayed on page
    assertThat(page.locator(GemText.selector())).hasCount(personGemIds.size());

    // Fill in GemTextInput field
    page.locator(GemTextInput.selector()).fill("Neuer Name");
    // Build person
    page.locator(GemButton.selector()).click();

    // Let frontend communicate with backend and wait for response
    page.waitForLoadState(LoadState.NETWORKIDLE);

    // Assert that one more person is displayed
    assertThat(page.locator(GemText.selector())).hasCount(personGemIds.size() + 1);
  }
}
