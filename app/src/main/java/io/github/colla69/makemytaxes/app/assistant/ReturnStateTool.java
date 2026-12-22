package io.github.colla69.makemytaxes.app.assistant;

import io.github.colla69.makemytaxes.app.storage.ExpenseStore;
import io.github.colla69.makemytaxes.app.storage.ExpenseStore.StoredExpense;
import io.github.colla69.makemytaxes.app.storage.FormStore;
import io.github.colla69.makemytaxes.app.storage.HouseholdStore;
import io.github.colla69.makemytaxes.app.storage.HouseholdStore.StoredPerson;
import io.github.colla69.makemytaxes.app.storage.HouseholdStore.StoredReturn;
import io.github.colla69.makemytaxes.core.GermanFormats;
import io.github.colla69.makemytaxes.core.TaxYear;
import io.github.colla69.makemytaxes.core.expense.Expense;
import io.github.colla69.makemytaxes.core.filing.FilingCheck;
import io.github.colla69.makemytaxes.core.form.AnlageN;
import io.github.colla69.makemytaxes.core.form.ExtraordinaryBurdensForm;
import io.github.colla69.makemytaxes.core.form.Field;
import io.github.colla69.makemytaxes.core.form.FilingCheckForm;
import io.github.colla69.makemytaxes.core.form.FormModule;
import io.github.colla69.makemytaxes.core.form.Forms;
import io.github.colla69.makemytaxes.core.form.MedicalCostEstimate;
import io.github.colla69.makemytaxes.core.form.Source;
import io.github.colla69.makemytaxes.core.form.WorkExpenseEstimate;
import io.github.colla69.makemytaxes.core.form.WorkExpenseSources;
import io.github.colla69.makemytaxes.core.year.YearPack;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * The MCP tool that reads the state of each return that the question sees, as the review page
 * shows it: the filing check, the required fields without a value, the expenses and the estimates.
 * It uses the same core classes as the review page, so the two cannot disagree. It changes nothing.
 */
@Component
class ReturnStateTool {

  static final String READ_RETURN = "read_return";

  static final Map<String, Object> DEFINITION =
      Map.of(
          "name",
          READ_RETURN,
          "description",
          "Liest den Stand jeder Erklärung dieser Frage, wie ihn die Übersicht zeigt: das Ergebnis"
              + " der Prüfung der Abgabepflicht mit den offenen Fragen, die Pflichtfelder ohne"
              + " Wert, die Ausgaben mit ihrem Nachweis, die Ausgaben ohne Beleg oder ohne"
              + " Vordruck und die Schätzungen der Werbungskosten und der Krankheitskosten mit"
              + " den Sätzen, Grenzen und Quellen des Jahres.",
          "inputSchema",
          Map.of("type", "object", "properties", Map.of()));

  /** The review page states the same limit under each result of the check. */
  private static final String FILING_CHECK_SCOPE =
      "- Grenze der Prüfung: Sie gilt nicht für verheiratete oder geschiedene Personen, nicht für"
          + " Personen ohne Wohnsitz in Deutschland und nicht für Eltern, die einen Freibetrag"
          + " teilen (§ 46 Abs. 2 Nr. 3a, 4a, 6, 7 und 9 EStG).\n";

  private final HouseholdStore household;
  private final FormStore forms;
  private final ExpenseStore expenses;

  ReturnStateTool(HouseholdStore household, FormStore forms, ExpenseStore expenses) {
    this.household = household;
    this.forms = forms;
    this.expenses = expenses;
  }

  Map<String, Object> call(DocumentAccess access) {
    if (access.taxYear() == null) {
      return McpController.toolText("Diese Frage sieht keine Erklärung, also kein Jahr.", true);
    }
    Optional<YearPack> pack = YearPack.of(access.taxYear());
    if (pack.isEmpty()) {
      return McpController.toolText(
          "Für das Jahr " + access.taxYear().value() + " hat die App noch keine Werte.", true);
    }
    StringBuilder text = new StringBuilder();
    for (StoredPerson person : household.persons()) {
      for (StoredReturn stored : person.returns()) {
        if (access.returnIds().contains(stored.id())) {
          appendReturn(text, person.name(), stored, pack.get());
        }
      }
    }
    return McpController.toolText(text.toString(), false);
  }

  private void appendReturn(StringBuilder text, String person, StoredReturn stored, YearPack pack) {
    long returnId = stored.id();
    List<Expense> stated = expenses.expensesOf(returnId).stream().map(StoredExpense::expense).toList();
    text.append("# Stand der Steuererklärung ")
        .append(stored.taxYear().value())
        .append(" von ")
        .append(person)
        .append("\n");
    appendFilingCheck(
        text,
        FilingCheck.of(pack, forms.answers(returnId, FilingCheckForm.ID)),
        stored.taxYear().value());
    appendMissing(text, returnId, Forms.of(stored.taxYear()));
    appendExpenses(text, expenses.expensesOf(returnId));
    appendWithoutReceipt(text, stated);
    appendWithoutForm(text, stated, stored.taxYear());
    appendWorkExpenses(
        text, WorkExpenseEstimate.of(pack, forms.answers(returnId, AnlageN.ID), stated), pack);
    appendMedical(
        text,
        MedicalCostEstimate.of(
            pack,
            forms.answers(returnId, AnlageN.ID),
            forms.answers(returnId, ExtraordinaryBurdensForm.ID),
            stated));
    text.append("\n");
  }

  private static void appendFilingCheck(
      StringBuilder text, FilingCheck.Result result, int year) {
    text.append("## Prüfung der Abgabepflicht\n")
        .append("- Ergebnis: ")
        .append(
            switch (result.status()) {
              case MANDATORY -> "Pflichtveranlagung";
              case VOLUNTARY -> "freiwillige Abgabe (§ 46 Abs. 2 Nr. 8 EStG)";
              case OPEN -> "offen, weil Fragen unbeantwortet sind";
            })
        .append("\n");
    for (FilingCheck.Reason reason : result.yes()) {
      text.append("- Mit Ja beantwortet: ").append(reason(reason)).append("\n");
    }
    for (FilingCheck.Reason reason : result.open()) {
      text.append("- Unbeantwortet: ").append(reason(reason)).append("\n");
    }
    text.append("- Frist bei Pflicht: ")
        .append(GermanFormats.format(result.mandatoryDeadline()))
        .append(LocalDate.now().isAfter(result.mandatoryDeadline()) ? ", schon abgelaufen" : "")
        .append(" (")
        .append(mandatoryDeadlineSources(year))
        .append(")")
        .append("\n- Frist bei freiwilliger Abgabe: ")
        .append(GermanFormats.format(result.voluntaryDeadline()))
        .append(" (§ 169 Abs. 2 Nr. 2 und § 170 Abs. 1 AO)\n")
        .append(FILING_CHECK_SCOPE);
  }

  /**
   * Art. 97 § 36 Abs. 3 EGAO extends the period of § 149 Abs. 2 AO for 2020 and 2021 (ten months),
   * 2022 (nine months) and 2023 (eight months), and for no later year.
   */
  static String mandatoryDeadlineSources(int year) {
    return year >= 2020 && year <= 2023
        ? "§ 149 Abs. 2 AO, Art. 97 § 36 Abs. 3 EGAO, § 108 Abs. 3 AO"
        : "§ 149 Abs. 2 AO, § 108 Abs. 3 AO";
  }

  private static String reason(FilingCheck.Reason reason) {
    return reason.question() + " (" + reason.source() + ")";
  }

  private void appendMissing(StringBuilder text, long returnId, List<FormModule> modules) {
    text.append("## Pflichtfelder ohne Wert\n");
    boolean none = true;
    for (FormModule form : modules) {
      if (form.id().equals(FilingCheckForm.ID)) {
        continue;
      }
      for (Field field : form.missing(forms.answers(returnId, form.id()))) {
        none = false;
        text.append("- ")
            .append(form.title())
            .append(", ")
            .append(FormTools.line(field.line()))
            .append(": ")
            .append(field.label())
            .append(" [")
            .append(form.id())
            .append("/")
            .append(field.id())
            .append("]\n");
      }
    }
    if (none) {
      text.append("- keine\n");
    }
  }

  private static void appendExpenses(StringBuilder text, List<StoredExpense> stored) {
    text.append("## Ausgaben\n");
    if (stored.isEmpty()) {
      text.append("- keine\n");
    }
    for (StoredExpense expense : stored) {
      text.append("- Ausgabe-Nr. ").append(expense.id()).append(": ").append(describe(expense.expense()));
      if (expense.expense().refunded().isPositive()) {
        text.append(", erstattet ").append(GermanFormats.format(expense.expense().refunded())).append(" EUR");
      }
      text.append(", Nachweis: ").append(Source.of(expense.expense().evidence()).label()).append("\n");
    }
  }

  private static void appendWithoutReceipt(StringBuilder text, List<Expense> stated) {
    text.append("## Ausgaben ohne Beleg\n");
    List<Expense> without = stated.stream().filter(expense -> !expense.hasEvidence()).toList();
    appendList(text, without);
  }

  /** A cost that no form shows yet must stay visible, or its deduction is lost in silence. */
  private static void appendWithoutForm(StringBuilder text, List<Expense> stated, TaxYear taxYear) {
    text.append("## Ausgaben, die noch kein Vordruck zeigt\n");
    List<Expense> without =
        stated.stream()
            .filter(expense -> !Forms.showExpense(taxYear, expense.purpose().topic()))
            .toList();
    appendList(text, without);
  }

  private static void appendList(StringBuilder text, List<Expense> listed) {
    if (listed.isEmpty()) {
      text.append("- keine\n");
    }
    for (Expense expense : listed) {
      text.append("- ").append(describe(expense)).append("\n");
    }
  }

  private static String describe(Expense expense) {
    return expense.purpose().topic().label()
        + ", "
        + expense.purpose().description()
        + ", "
        + GermanFormats.format(expense.payment().amount())
        + " EUR, bezahlt am "
        + GermanFormats.format(expense.payment().paidOn());
  }

  private static void appendWorkExpenses(
      StringBuilder text, WorkExpenseEstimate estimate, YearPack pack) {
    WorkExpenseSources sources = WorkExpenseSources.of(pack.taxYear().value());
    String rate =
        sources.commute().oneRate()
            ? GermanFormats.format(pack.commutePerKmFirst20()) + " EUR je vollen Kilometer"
            : GermanFormats.format(pack.commutePerKmFirst20())
                + " EUR je vollen Kilometer bis 20 km, "
                + GermanFormats.format(pack.commutePerKmFrom21())
                + " EUR ab dem 21. Kilometer";
    text.append("## Schätzung der Werbungskosten\n")
        .append(amount("Wege zur Arbeit", GermanFormats.format(estimate.commute())))
        .append(amount("Homeoffice", GermanFormats.format(estimate.homeOffice())))
        .append(amount("Erfasste Ausgaben", GermanFormats.format(estimate.listed())))
        .append(amount("Summe", GermanFormats.format(estimate.total())))
        .append(
            amount(
                "Arbeitnehmer-Pauschbetrag (§ 9a Satz 1 Nr. 1 Buchstabe a EStG)",
                GermanFormats.format(estimate.lumpSum())))
        .append("- Ergebnis: ")
        .append(
            estimate.isAboveLumpSum()
                ? "Die Werbungskosten liegen über dem Pauschbetrag und zählen in voller Höhe."
                : "Die Werbungskosten liegen nicht über dem Pauschbetrag. Das Finanzamt setzt den"
                    + " Pauschbetrag an.")
        .append("\n- Satz Wege zur Arbeit: ")
        .append(rate)
        .append(", für jeden Tag an der ersten Tätigkeitsstätte. Ohne eigenen oder überlassenen")
        .append(" Kraftwagen höchstens ")
        .append(GermanFormats.format(pack.commuteLimitWithoutCar()))
        .append(" EUR im Jahr. Quelle: ")
        .append(sources.commute().source())
        .append(". Arbeitgeberleistungen mindern den Betrag: § 9 Abs. 1 Satz 3 Nr. 4 Satz 5,")
        .append(" § 3 Nr. 15 Satz 3 und § 40 Abs. 2 Satz 2 Nr. 1 EStG.\n- Satz Homeoffice: ")
        .append(GermanFormats.format(pack.homeOfficePerDay()))
        .append(" EUR für jeden ")
        .append(sources.homeOfficeDays())
        .append(", höchstens ")
        .append(GermanFormats.format(pack.homeOfficeLimit()))
        .append(" EUR im Jahr. Quelle: ")
        .append(sources.homeOffice())
        .append(" mit § 9 Abs. 5 EStG.\n")
        .append("- Erfasste Ausgaben: die Summe der Beträge, die der Nutzer als Werbungskosten")
        .append(" erfasst hat. Die App verteilt keine Kosten über mehrere Jahre (Absetzung für")
        .append(" Abnutzung, § 9 Abs. 1 Satz 3 Nr. 6 und 7 EStG). Bei teuren Arbeitsmitteln muss")
        .append(" das gesondert geprüft werden.\n");
    if (sources.unionFeesBesideLumpSum()) {
      text.append("- Beiträge an Gewerkschaften zählen neben dem Pauschbetrag (§ 9a Satz 3 EStG).\n");
    }
  }

  private static void appendMedical(StringBuilder text, MedicalCostEstimate estimate) {
    text.append("## Schätzung der Krankheitskosten\n");
    if (!estimate.hasCosts()) {
      text.append("- keine Krankheitskosten erfasst\n");
      return;
    }
    text.append(amount("Krankheitskosten", GermanFormats.format(estimate.costs())))
        .append(amount("Erstattungen", GermanFormats.format(estimate.refunds())))
        .append(amount("Belastung", GermanFormats.format(estimate.burden())))
        .append(amount("Gesamtbetrag der Einkünfte, geschätzt", GermanFormats.format(estimate.totalIncome())))
        .append("- Gruppe: ")
        .append(estimate.group().label())
        .append(", Prozentsätze ")
        .append(estimate.group().percents())
        .append("\n")
        .append(amount("Zumutbare Belastung", GermanFormats.format(estimate.reasonableBurden())))
        .append(amount("Abziehbarer Teil", GermanFormats.format(estimate.deductible())));
    if (!estimate.wageKnown()) {
      text.append("- Der abziehbare Teil fehlt noch: In Anlage N fehlt der Bruttoarbeitslohn.\n");
    }
    text.append(
        "- Quellen: Nur der Teil der Belastung über der zumutbaren Belastung mindert den"
            + " Gesamtbetrag der Einkünfte (§ 33 Abs. 1 EStG). Die Prozentsätze stehen in § 33"
            + " Abs. 3 EStG, für einen Gesamtbetrag der Einkünfte bis 15.340 EUR, bis 51.130 EUR"
            + " und darüber, jede Stufe mit ihrem eigenen Prozentsatz. Den Gesamtbetrag der"
            + " Einkünfte schätzt die App aus dem Bruttoarbeitslohn abzüglich der Werbungskosten"
            + " oder des höheren Arbeitnehmer-Pauschbetrags (§ 2 Abs. 3 und § 9a EStG). Andere"
            + " Einkünfte kennt die App nicht. Den Altersentlastungsbetrag und den"
            + " Entlastungsbetrag für Alleinerziehende zieht die Schätzung nicht ab, sodass sie für"
            + " eine Person mit einem davon zu hoch ist.\n");
  }

  private static String amount(String label, String value) {
    return "- " + label + ": " + value + " EUR\n";
  }
}
