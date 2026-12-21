package io.github.colla69.makemytaxes.app.assistant;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The text of a real official form of the law library, which is public and holds no personal data. */
class FormPdfTest {

  @Test
  void theLinesThatTheAppDoesNotCoverKeepTheirNumbers() {
    String text = FormPdf.text(Path.of("..", "law", "forms", "2025", "anlage-n-2025.pdf"));

    assertTrue(text.startsWith("--- Seite 1\n"), text);
    for (String line : new String[] {"17", "28", "34", "59"}) {
      assertTrue(text.contains("\n" + line + " "), "line " + line + ":\n" + text);
    }
  }
}
