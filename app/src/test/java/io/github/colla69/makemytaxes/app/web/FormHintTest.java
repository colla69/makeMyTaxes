package io.github.colla69.makemytaxes.app.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.colla69.makemytaxes.core.TaxYear;
import io.github.colla69.makemytaxes.core.form.Field;
import io.github.colla69.makemytaxes.core.form.FormModule;
import io.github.colla69.makemytaxes.core.form.Forms;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.Test;

/** The template shows the "?" only for a field with a hint, so a missing hint shows nothing. */
class FormHintTest {

  // Wider than the years with forms, so that a new year pack is checked without a change here.
  private static final int FIRST_YEAR = 2000;
  private static final int LAST_YEAR = 2100;

  @Test
  void everyFieldOfEveryFormHasAHint() throws IOException {
    Properties messages = messages();
    List<String> missing = new ArrayList<>();
    List<Integer> checked = new ArrayList<>();
    for (int year = FIRST_YEAR; year <= LAST_YEAR; year++) {
      List<FormModule> forms = Forms.of(new TaxYear(year));
      if (!forms.isEmpty()) {
        checked.add(year);
      }
      for (FormModule form : forms) {
        for (Field field : form.fields()) {
          String key = "hint." + form.id() + "." + field.hintId();
          if (!messages.containsKey(key) && !missing.contains(key)) {
            missing.add(key);
          }
        }
      }
    }
    assertTrue(checked.containsAll(List.of(2022, 2025, 2026)), "Years with forms: " + checked);
    assertEquals(List.of(), missing);
  }

  private static Properties messages() throws IOException {
    Properties messages = new Properties();
    try (InputStream stream = FormHintTest.class.getResourceAsStream("/messages.properties")) {
      messages.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
    }
    return messages;
  }
}
