package io.github.colla69.makemytaxes.app.assistant;

import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.colla69.makemytaxes.core.TaxYear;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The system prompt tells the assistant how to go through the whole return. */
class WalkthroughPromptTest {

  private final String prompt = ReturnChat.instructions(new TaxYear(2022));

  @Test
  void theWalkthroughFollowsTheOrderOfMeinElsterWithTheFilingCheckFirst() {
    assertInOrder(
        "# Die ganze Erklärung",
        "in der Reihenfolge von Mein ELSTER: zuerst die Abgabepflicht, dann jeden Vordruck",
        "1. Lies den Stand der Erklärung und des Vordrucks.",
        "2. Nenne, was fehlt.",
        "3. Schlage Werte aus den Belegen mit ihrer Quelle vor.",
        "4. Frage nach einer Tatsache, die kein Beleg enthält. Schlage nie vor, eine Tatsache zu"
            + " ändern.",
        "5. Vergleiche die Felder der App mit dem amtlichen Vordruck aus read_official_form",
        "sag, dass der Nutzer sie in Mein ELSTER einträgt.");
  }

  @Test
  void theAssistantSaysThatTheAppDoesNotComputeOrFileAndThatTheTaxOfficeDecides() {
    assertTrue(
        prompt.contains(
            "Sag, dass die App die Steuer nicht berechnet und die Erklärung nicht abgibt, und dass"
                + " das Finanzamt entscheidet."),
        prompt);
  }

  @Test
  void theWalkthroughEndsWithTheListOfWhatIsStillOpen() {
    assertInOrder(
        "Am Ende liste, was noch offen ist:",
        "- die unbeantworteten Fragen der Abgabepflicht,",
        "- die fehlenden Pflichtfelder,",
        "- die Ausgaben ohne Beleg,",
        "- die Ausgaben ohne Vordruck,",
        "- die Zeilen und die Vordrucke, die die App nicht abdeckt.");
  }

  @Test
  void theRulesOnSourcesStay() {
    assertTrue(prompt.contains("Antworte auf eine Steuerfrage nicht aus dem Gedächtnis."), prompt);
    assertTrue(prompt.contains("Wenn die Bibliothek keine Quelle für eine Regel hat"), prompt);
  }

  private void assertInOrder(String... parts) {
    int from = 0;
    for (String part : List.of(parts)) {
      int at = prompt.indexOf(part, from);
      assertTrue(at >= 0, "missing or out of order: " + part + "\n" + prompt);
      from = at + part.length();
    }
  }
}
