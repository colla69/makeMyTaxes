package io.github.colla69.makemytaxes.app.web;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import io.github.colla69.makemytaxes.app.assistant.Assistant;
import io.github.colla69.makemytaxes.app.assistant.FakeAssistant;
import io.github.colla69.makemytaxes.app.storage.FormStore;
import io.github.colla69.makemytaxes.app.storage.HouseholdStore;
import io.github.colla69.makemytaxes.core.TaxYear;
import io.github.colla69.makemytaxes.core.form.Answers;
import io.github.colla69.makemytaxes.core.form.MainForm;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** The walkthrough of the whole return, started from the chat panel, with the fake assistant. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(AssistantWalkthroughBrowserTest.Fake.class)
class AssistantWalkthroughBrowserTest {

  @TestConfiguration
  static class Fake {
    @Bean
    @Primary
    FakeAssistant fakeAssistant() {
      return new FakeAssistant();
    }
  }

  private static final String WALKTHROUGH =
      "Geh mit mir die ganze Erklärung Schritt für Schritt durch.";

  @TempDir static Path databaseFolder;

  private static Playwright playwright;
  private static Browser browser;

  @LocalServerPort private int port;

  @Autowired private HouseholdStore household;

  @Autowired private FormStore forms;

  @Autowired private Assistant assistant;

  @DynamicPropertySource
  static void databaseProperties(DynamicPropertyRegistry registry) {
    registry.add(
        "makemytaxes.database.path",
        () -> databaseFolder.resolve("assistant-walkthrough.db").toString());
    registry.add("makemytaxes.database.passphrase", () -> "made-up-test-passphrase");
  }

  @BeforeAll
  static void startBrowser() {
    playwright = Playwright.create();
    browser = playwright.chromium().launch();
  }

  @AfterAll
  static void stopBrowser() {
    browser.close();
    playwright.close();
  }

  @Test
  void theButtonStartsTheWalkthroughWithTheStateOfTheReturnAndShowsTheAnswer() {
    long personId = addPerson();
    household.switchAssistant(personId, true);
    long returnId = household.addReturn(personId, new TaxYear(2022));
    String street = "Made-up street " + UUID.randomUUID();
    forms.saveAnswer(returnId, MainForm.ID, "street", street);
    FakeAssistant fake = (FakeAssistant) assistant;
    fake.setAnswer("Made-up first step: Abgabepflicht");
    Page page = browser.newPage();
    page.navigate("http://127.0.0.1:" + port + "/returns/" + returnId);

    Locator panel = page.locator("#assistant-chat");
    panel
        .getByRole(
            AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Ganze Erklärung durchgehen"))
        .click();

    assertThat(panel.locator(".from-user")).hasText(WALKTHROUGH);
    assertThat(panel.locator(".from-assistant")).hasText("Made-up first step: Abgabepflicht");
    List<String> prompts = fake.prompts();
    assertFalse(prompts.isEmpty(), "the assistant got no prompt");
    String prompt = prompts.getLast();
    assertTrue(prompt.contains("# Die neue Frage\n" + WALKTHROUGH), prompt);
    assertTrue(prompt.contains(street), "the state of the return reaches the assistant");
    assertTrue(prompt.contains("# Die ganze Erklärung"), prompt);
  }

  private long addPerson() {
    String name = "Made-up " + UUID.randomUUID();
    household.addPerson(name, new Answers(Map.of()));
    return household.persons().stream()
        .filter(person -> person.name().equals(name))
        .findFirst()
        .orElseThrow()
        .id();
  }
}
