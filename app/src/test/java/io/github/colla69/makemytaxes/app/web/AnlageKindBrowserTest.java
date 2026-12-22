package io.github.colla69.makemytaxes.app.web;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.APIRequestContext;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.FormData;
import com.microsoft.playwright.options.RequestOptions;
import io.github.colla69.makemytaxes.core.form.AnlageKind;
import java.nio.file.Path;
import java.util.UUID;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** A child and a childcare cost appear on the lines of Anlage Kind in the review. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AnlageKindBrowserTest {

  @TempDir static Path databaseFolder;

  private static Playwright playwright;
  private static Browser browser;

  @LocalServerPort private int port;
  @Autowired private JdbcClient jdbcClient;

  @DynamicPropertySource
  static void databaseProperties(DynamicPropertyRegistry registry) {
    registry.add("makemytaxes.database.path", () -> databaseFolder.resolve("kind.db").toString());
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
  void aFieldOfAChildShowsItsItalianHintOnHover() {
    Page page = browser.newPage();
    String returnUrl = newReturn(page.request(), "2025");

    page.navigate(returnUrl + "/forms/" + AnlageKind.ID);
    Locator hint =
        page.locator(".field")
            .filter(new Locator.FilterOptions().setHas(page.locator("[name='child1-birthDate']")))
            .locator(".hint");
    assertThat(hint).hasText(Pattern.compile("^\\?"));
    assertThat(hint.locator(".hint-text")).isHidden();

    hint.hover();
    assertThat(hint.locator(".hint-text")).isVisible();
    assertThat(hint.locator(".hint-text")).containsText("data di nascita del figlio");
  }

  @Test
  void aChildAndAChildcareCostAppearOnTheAnlageKindLines() {
    Page page = browser.newPage();
    String returnUrl = newReturn(page.request(), "2025");

    page.navigate(returnUrl + "/forms/" + AnlageKind.ID);
    page.locator("[name='child1-firstName']").fill("Made-up Kind");
    page.locator("[name='child1-birthDate']").fill("15.05.2025");
    page.waitForNavigation(
        () ->
            page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Speichern"))
                .click());

    addChildcareCost(page, returnUrl, "10.03.2025", "450,00", "Made-up Kita");

    page.navigate(returnUrl + "/review");
    Locator form = page.locator(".review-form").filter(new Locator.FilterOptions().setHasText("Anlage Kind"));
    Locator name = row(form, "Vorname");
    assertThat(name).containsText("Made-up Kind");
    assertThat(name.locator("td").first()).hasText("5");
    Locator cost = row(form, "Made-up Kita");
    assertThat(cost.locator("td").first()).hasText("67");
    assertThat(cost).containsText("450,00");
    Locator borne = row(form, "Von mir getragene Kinderbetreuungskosten");
    assertThat(borne.locator("td").first()).hasText("72");
    assertThat(borne).containsText("450,00");
    assertThat(form.locator(".review-notes")).containsText("zählt 8 von 12 Monaten");
    assertThat(form.locator(".review-notes")).containsText("Günstigerprüfung nach § 31 EStG nicht");
    assertThat(page.locator("#without-form")).hasCount(0);
  }

  @Test
  void aStartedChildWithoutTheIdentificationNumberShowsTheMissingField() {
    Page page = browser.newPage();
    String returnUrl = newReturn(page.request(), "2025");

    page.request()
        .post(
            returnUrl + "/forms/" + AnlageKind.ID,
            RequestOptions.create()
                .setForm(
                    FormData.create()
                        .set("child1-firstName", "Made-up Kind")
                        .set("child1-birthDate", "15.11.2025")));

    page.navigate(returnUrl + "/forms/" + AnlageKind.ID);
    assertThat(page.locator("#missing")).containsText("Kind 1: Identifikationsnummer des Kindes");
    assertThat(page.locator("#missing")).containsText("Kind 1: Kindschaftsverhältnis zu Ihnen");
    assertThat(page.locator("#missing")).not().containsText("Familienkasse");
    assertThat(kindTab(page)).not().hasClass(java.util.regex.Pattern.compile("\\bdone\\b"));

    page.navigate(returnUrl + "/review");
    Locator form = page.locator(".review-form").filter(new Locator.FilterOptions().setHasText("Anlage Kind"));
    assertThat(form.locator(".warning")).containsText("Identifikationsnummer des Kindes");
    assertThat(form.locator(".review-notes")).containsText("Die Identifikationsnummer fehlt");
  }

  @Test
  void aReturnWithoutAChildShowsNoMissingField() {
    Page page = browser.newPage();
    String returnUrl = newReturn(page.request(), "2025");

    page.request()
        .post(
            returnUrl + "/forms/" + AnlageKind.ID,
            RequestOptions.create().setForm(FormData.create().set(AnlageKind.CHILD_COUNT, "1")));

    page.navigate(returnUrl + "/forms/" + AnlageKind.ID);
    assertThat(page.locator("#missing")).hasCount(0);

    page.navigate(returnUrl + "/review");
    Locator form = page.locator(".review-form").filter(new Locator.FilterOptions().setHasText("Anlage Kind"));
    assertThat(form).hasCount(1);
    assertThat(form.locator(".warning")).hasCount(0);
  }

  private static Locator kindTab(Page page) {
    return page.locator("nav .tabs a").filter(new Locator.FilterOptions().setHasText("Anlage Kind"));
  }

  @Test
  void a2024ReturnHasNoAnlageKindAndKeepsTheCostWithoutAForm() {
    Page page = browser.newPage();
    String returnUrl = newReturn(page.request(), "2024");
    addChildcareCost(page, returnUrl, "10.03.2024", "300,00", "Made-up Hort");

    page.navigate(returnUrl + "/review");

    assertThat(page.locator("#without-form")).containsText("Made-up Hort");
    assertThat(page.locator(".review-form h2").filter(new Locator.FilterOptions().setHasText("Anlage Kind")))
        .hasCount(0);
  }

  private static void addChildcareCost(
      Page page, String returnUrl, String paidOn, String amount, String description) {
    page.navigate(returnUrl);
    page.getByLabel("Datum").fill(paidOn);
    page.getByLabel("Betrag (EUR)").fill(amount);
    page.getByLabel("Kategorie").selectOption("CHILDCARE");
    page.getByLabel("Beschreibung").fill(description);
    page.getByLabel("Grundlage").fill("Made-up monthly fee");
    page.getByLabel("Beschreibung").press("Enter");
    assertThat(page.locator("#expenses tbody tr")).hasCount(1);
  }

  private static Locator row(Locator form, String label) {
    return form.locator("tbody tr").filter(new Locator.FilterOptions().setHasText(label));
  }

  /** A new person with a return of the year. Returns the address of the return. */
  private String newReturn(APIRequestContext http, String taxYear) {
    String base = "http://127.0.0.1:" + port;
    String lastName = UUID.randomUUID().toString();
    http.post(
        base + "/persons",
        RequestOptions.create()
            .setForm(FormData.create().set("firstName", "Made-up").set("lastName", lastName)));
    long personId =
        jdbcClient
            .sql("select id from person where name = ?")
            .param("Made-up " + lastName)
            .query(Long.class)
            .single();
    http.post(
        base + "/persons/" + personId + "/returns",
        RequestOptions.create().setForm(FormData.create().set("taxYear", taxYear)));
    long returnId =
        jdbcClient
            .sql("select id from tax_return where person_id = ?")
            .param(personId)
            .query(Long.class)
            .single();
    return base + "/returns/" + returnId;
  }
}
