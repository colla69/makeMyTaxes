package io.github.colla69.makemytaxes.app.assistant;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.colla69.makemytaxes.app.storage.ExpenseStore;
import io.github.colla69.makemytaxes.app.storage.FormStore;
import io.github.colla69.makemytaxes.app.storage.HouseholdStore;
import io.github.colla69.makemytaxes.app.storage.HouseholdStore.StoredPerson;
import io.github.colla69.makemytaxes.core.TaxYear;
import io.github.colla69.makemytaxes.core.expense.Evidence;
import io.github.colla69.makemytaxes.core.expense.Expense;
import io.github.colla69.makemytaxes.core.expense.ExpenseTopic;
import io.github.colla69.makemytaxes.core.expense.Money;
import io.github.colla69.makemytaxes.core.expense.Payment;
import io.github.colla69.makemytaxes.core.expense.Purpose;
import io.github.colla69.makemytaxes.core.form.AnlageN;
import io.github.colla69.makemytaxes.core.form.Answers;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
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

/**
 * The tool that reads the state of a return, with the fake assistant in place of Claude Code and
 * a made-up return. The values follow the year pack 2022: 0,30 EUR per km up to 20 km and an
 * employee lump sum of 1.200 EUR.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(McpReturnStateToolTest.Fake.class)
class McpReturnStateToolTest {

  @TestConfiguration
  static class Fake {
    @Bean
    @Primary
    FakeAssistant fakeAssistant() {
      return new FakeAssistant();
    }
  }

  private static final TaxYear YEAR = new TaxYear(2022);

  @TempDir static Path databaseFolder;

  @LocalServerPort private int port;

  @Autowired private HouseholdStore household;

  @Autowired private FormStore forms;

  @Autowired private ExpenseStore expenses;

  @Autowired private PersonAssistant personAssistant;

  @Autowired private Assistant assistant;

  private final HttpClient client = HttpClient.newHttpClient();

  private record MadeUpReturn(long personId, long returnId) {}

  @DynamicPropertySource
  static void databaseProperties(DynamicPropertyRegistry registry) {
    registry.add(
        "makemytaxes.database.path", () -> databaseFolder.resolve("return-state.db").toString());
    registry.add("makemytaxes.database.passphrase", () -> "made-up-test-passphrase");
  }

  @BeforeEach
  void turnTheAssistantOffForEveryone() {
    for (StoredPerson person : household.persons()) {
      household.switchAssistant(person.id(), false);
    }
    fake().setDuringQuestion(access -> {});
  }

  @Test
  void theToolReadsWhatTheReviewPageShows() throws Exception {
    MadeUpReturn open = addReturn();
    household.switchAssistant(open.personId(), true);
    forms.saveAnswer(open.returnId(), AnlageN.ID, "commuteDays", "100");
    forms.saveAnswer(open.returnId(), AnlageN.ID, "commuteKm", "10");
    expenses.add(
        open.returnId(),
        new Expense(
            new Payment(LocalDate.of(2022, 3, 4), Money.ofCents(12_345)),
            new Purpose(ExpenseTopic.WORK_EQUIPMENT, "Made-up desk lamp"),
            "made-up drawer"),
        null);
    expenses.add(
        open.returnId(),
        new Expense(
            new Payment(LocalDate.of(2022, 5, 6), Money.ofCents(20_000)),
            new Purpose(ExpenseTopic.INSURANCE, "Made-up liability insurance"),
            new Evidence("", null, "Made-up bank statement")),
        null);
    expenses.add(
        open.returnId(),
        new Expense(
            new Payment(LocalDate.of(2022, 7, 8), Money.ofCents(50_000)),
            new Purpose(ExpenseTopic.MEDICAL, "Made-up glasses"),
            new Evidence("", null, "Made-up invoice"),
            Money.ofCents(10_000)),
        null);

    String text = readReturn(open);

    assertTrue(text.contains("\"isError\":false"), text);
    assertTrue(text.contains("## Prüfung der Abgabepflicht"), text);
    assertTrue(text.contains("- Ergebnis: offen"), "no question is answered yet: " + text);
    assertTrue(
        text.contains("- Unbeantwortet: Einkünfte ohne Lohnsteuerabzug"),
        "an unanswered question with its source: " + text);
    assertTrue(
        text.contains("Sie gilt nicht für verheiratete oder geschiedene Personen"),
        "the limit of the filing check: " + text);
    assertTrue(text.contains("(§ 169 Abs. 2 Nr. 2 und § 170 Abs. 1 AO)"), text);
    assertTrue(
        text.contains("(§ 149 Abs. 2 AO, Art. 97 § 36 Abs. 3 EGAO, § 108 Abs. 3 AO)"),
        "the extended period of 2022: " + text);
    assertTrue(
        text.contains("Bruttoarbeitslohn (EUR) [" + AnlageN.ID + "/grossWage]"),
        "a required field without a value: " + text);
    assertTrue(
        text.contains(
            "Arbeitsmittel (Anlage N), Made-up desk lamp, 123,45 EUR, bezahlt am 04.03.2022,"
                + " Nachweis: Hinweis: made-up drawer, Beleg fehlt"),
        "an expense with its evidence: " + text);
    assertTrue(
        text.contains("erstattet 100,00 EUR, Nachweis: Grundlage: Made-up invoice"), text);
    assertTrue(
        section(text, "## Ausgaben ohne Beleg").contains("Made-up desk lamp")
            && !section(text, "## Ausgaben ohne Beleg").contains("Made-up glasses"),
        "only the expense without evidence: " + text);
    assertTrue(
        section(text, "## Ausgaben, die noch kein Vordruck zeigt")
                .contains("Made-up liability insurance")
            && !section(text, "## Ausgaben, die noch kein Vordruck zeigt")
                .contains("Made-up desk lamp"),
        "only the expense that no form shows: " + text);
    assertTrue(text.contains("- Wege zur Arbeit: 300,00 EUR"), text);
    assertTrue(text.contains("- Erfasste Ausgaben: 123,45 EUR"), text);
    assertTrue(
        text.contains("Arbeitnehmer-Pauschbetrag (§ 9a Satz 1 Nr. 1 Buchstabe a EStG): 1.200,00 EUR"),
        text);
    assertTrue(text.contains("Quelle: § 9 Abs. 1 Satz 3 Nr. 4 Satz 2 und 8 EStG"), text);
    assertTrue(text.contains("Quelle: § 4 Abs. 5 Satz 1 Nr. 6b Satz 4 EStG"), text);
    assertTrue(text.contains("- Krankheitskosten: 500,00 EUR"), text);
    assertTrue(text.contains("- Belastung: 400,00 EUR"), text);
    assertTrue(text.contains("(§ 33 Abs. 1 EStG)"), text);
    assertTrue(text.contains("§ 9 Abs. 1 Satz 3 Nr. 6 und 7 EStG"), "the depreciation note: " + text);
    assertTrue(text.contains("Entlastungsbetrag für Alleinerziehende"), text);
  }

  @Test
  void theToolLeavesOutAReturnThatTheAssistantDoesNotSee() throws Exception {
    MadeUpReturn open = addReturn();
    MadeUpReturn other = addReturn();
    household.switchAssistant(open.personId(), true);
    expenses.add(
        other.returnId(),
        new Expense(
            new Payment(LocalDate.of(2022, 3, 4), Money.ofCents(1_000)),
            new Purpose(ExpenseTopic.WORK_OTHER, "Made-up unseen cost"),
            ""),
        null);

    String text = readReturn(open);

    assertTrue(text.contains("\"isError\":false"), text);
    assertFalse(text.contains("Made-up unseen cost"), "the other return stays out: " + text);
  }

  @Test
  void theSystemPromptNamesTheTool() throws Exception {
    MadeUpReturn open = addReturn();
    household.switchAssistant(open.personId(), true);

    personAssistant.askAboutReturn(open.returnId(), "Made-up question about what is open");

    assertTrue(fake().prompts().getLast().contains("read_return"));
  }

  private String readReturn(MadeUpReturn open) throws Exception {
    List<String> bodies = new ArrayList<>();
    fake().setDuringQuestion(access -> bodies.add(call(access.token())));
    personAssistant.askAboutReturn(open.returnId(), "Made-up question about the return");
    return bodies.getFirst();
  }

  /** The lines of one section, up to the next heading. */
  private static String section(String text, String heading) {
    int start = text.indexOf(heading);
    int end = text.indexOf("\\n## ", start + heading.length());
    return text.substring(start, end < 0 ? text.length() : end);
  }

  private String call(String token) throws Exception {
    String body =
        """
        {"jsonrpc":"2.0","method":"tools/call","id":5,"params":{"name":"read_return",\
        "arguments":{}}}""";
    HttpRequest request =
        HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/mcp"))
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer " + token)
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build();
    return client.send(request, HttpResponse.BodyHandlers.ofString()).body();
  }

  private MadeUpReturn addReturn() {
    String name = "Made-up " + UUID.randomUUID();
    household.addPerson(name, new Answers(Map.of()));
    long personId =
        household.persons().stream()
            .filter(person -> person.name().equals(name))
            .findFirst()
            .orElseThrow()
            .id();
    return new MadeUpReturn(personId, household.addReturn(personId, YEAR));
  }

  private FakeAssistant fake() {
    return (FakeAssistant) assistant;
  }
}
