package io.github.colla69.makemytaxes.core.form;

import io.github.colla69.makemytaxes.core.GermanFormats;
import io.github.colla69.makemytaxes.core.expense.Expense;
import io.github.colla69.makemytaxes.core.year.YearPack;
import java.util.ArrayList;
import java.util.List;

/** The questions of the filing check. The answers go on no form, so review has no lines. */
public final class FilingCheckForm implements FormModule {

  public static final String ID = "filing-check";

  private static final String SECTION = "Müssen Sie eine Erklärung abgeben?";

  private static final int FIRST_YEAR_WITH_REFUND_RULE = 2026;

  private static final int FIRST_YEAR_WITHOUT_REDUCED_PAYROLL_RATE = 2025;

  /**
   * § 52(36) sentence 3 EStG, versions of 30.06.2025 and 31.12.2025, applies the new § 46(2) no. 3
   * "erstmals ab dem 1. Januar 2026". The law library does not settle whether the assessment of
   * 2025, made in 2026, uses it. Without a source, the check asks both versions for 2025.
   */
  private static final int UNCLEAR_HEALTH_RULE_YEAR = 2025;

  private static final int FIRST_YEAR_WITH_RETAINED_PROFIT_RULE = 2024;

  private final YearPack pack;

  public FilingCheckForm(YearPack pack) {
    this.pack = pack;
  }

  @Override
  public String id() {
    return ID;
  }

  @Override
  public String title() {
    return "Abgabepflicht";
  }

  /**
   * The cases of § 46(2) no. 1 to 7 EStG, of § 56 sentence 2 EStDV and of § 32d(3) sentence 3 EStG,
   * except no. 3a. No. 3a needs spouses "die nach den §§ 26, 26b zusammen zur Einkommensteuer zu
   * veranlagen sind", and the app has no joint return. No. 7 a stays: its wording needs only a
   * spouse of § 1a(1) no. 2 EStG in the wage tax features, not a joint assessment. Versions of
   * 30.06.2022 to 05.11.2026.
   */
  @Override
  public List<Field> fields() {
    String income = GermanFormats.format(pack.benefitAndOtherIncomeLimit());
    String wage = GermanFormats.format(pack.wageLimit());
    List<Field> fields = new ArrayList<>(dutyQuestions(income, wage));
    if (pack.taxYear().value() == UNCLEAR_HEALTH_RULE_YEAR) {
      fields.add(
          fields.indexOf(field(fields, "healthAllowance")) + 1,
          question("healthRefund", "§ 46 Abs. 2 Nr. 3 EStG, ab 2026", refundQuestion(income, wage)));
    }
    return List.copyOf(fields);
  }

  private List<Field> dutyQuestions(String income, String wage) {
    return List.of(
        question(
            "otherIncome",
            "§ 46 Abs. 2 Nr. 1 EStG",
            "Einkünfte ohne Lohnsteuerabzug, etwa aus Vermietung oder einem Nebenjob, über "
                + income
                + " Euro?"),
        question(
            "benefits",
            "§ 46 Abs. 2 Nr. 1 EStG",
            "Lohnersatzleistungen wie Arbeitslosengeld, Elterngeld oder Krankengeld über "
                + income
                + " Euro?"),
        question(
            "severalEmployers",
            "§ 46 Abs. 2 Nr. 2 EStG",
            "Arbeitslohn von zwei oder mehr Arbeitgebern gleichzeitig?"),
        question("healthAllowance", "§ 46 Abs. 2 Nr. 3 EStG", healthQuestion(income, wage)),
        question(
            "wageTaxAllowance",
            "§ 46 Abs. 2 Nr. 4 EStG",
            "Arbeitslohn über "
                + wage
                + " Euro, und ein Freibetrag nach § 39a Abs. 1 Satz 1 Nr. 1 bis 3, 5 oder 6 EStG in"
                + " Ihren Lohnsteuerabzugsmerkmalen?"),
        question(
            "specialPayment",
            "§ 46 Abs. 2 Nr. 5 EStG",
            specialPaymentQuestion()),
        question(
            "certificateS",
            "§ 46 Abs. 2 Nr. 5a EStG",
            "Steht der Großbuchstabe S auf Ihrer Lohnsteuerbescheinigung?"),
        question(
            "remarried",
            "§ 46 Abs. 2 Nr. 6 EStG",
            "Wurde Ihre Ehe in diesem Jahr durch Tod, Scheidung oder Aufhebung aufgelöst, und haben"
                + " Sie oder Ihr früherer Ehegatte im selben Jahr wieder geheiratet?"),
        question(
            "parentsSplit",
            "§ 46 Abs. 2 Nr. 4a EStG",
            "Erfüllen Sie und der andere Elternteil Ihres Kindes die Voraussetzungen des § 26 Abs. 1"
                + " Satz 1 EStG nicht, etwa weil Sie nicht verheiratet sind, dauernd getrennt leben"
                + " oder einer von Ihnen nicht unbeschränkt steuerpflichtig ist, und beantragen Sie"
                + " beide gemeinsam,"
                + " den Freibetrag nach § 33a Abs. 2 EStG oder den Pauschbetrag für Menschen mit"
                + " Behinderungen oder für Hinterbliebene nach § 33b Abs. 5 EStG anders als je zur"
                + " Hälfte aufzuteilen?"),
        question(
            "spouseAbroad",
            "§ 46 Abs. 2 Nr. 7 Buchst. a EStG",
            "Sind Sie nach § 1 Abs. 1 EStG unbeschränkt steuerpflichtig, und wurde bei der Bildung"
                + " Ihrer Lohnsteuerabzugsmerkmale ein Ehegatte im Sinne des § 1a Abs. 1 Nr. 2 EStG"
                + " berücksichtigt?"),
        question(
            "treatedAsResident",
            "§ 46 Abs. 2 Nr. 7 Buchst. b EStG",
            "Werden Sie nach § 1 Abs. 3 oder § 1a EStG als unbeschränkt steuerpflichtig behandelt,"
                + " und hat das Finanzamt Ihre Lohnsteuerabzugsmerkmale nach § 39 Abs. 2 EStG"
                + " gebildet?"),
        question("lossCarryForward", "§ 56 Satz 2 EStDV", lossQuestion()),
        question(
            "untaxedCapitalIncome",
            "§ 32d Abs. 3 Satz 3 EStG",
            "Hatten Sie steuerpflichtige Kapitalerträge, von denen keine Kapitalertragsteuer"
                + " einbehalten wurde, etwa Zinsen von einer Bank im Ausland oder aus einem privaten"
                + " Darlehen?"),
        question(
            "officeRequest",
            "§ 149 Abs. 1 AO",
            "Hat das Finanzamt Sie aufgefordert, für dieses Jahr eine Erklärung abzugeben?"));
  }

  /**
   * § 46(2) no. 3 EStG. From 2026, a refund of health and care insurance contributions over 410
   * euros decides, and no longer the Vorsorgepauschale: § 52(36) sentence 3 EStG. Both versions
   * name the same 410 euros as no. 1.
   */
  private String healthQuestion(String income, String wage) {
    if (pack.taxYear().value() >= FIRST_YEAR_WITH_REFUND_RULE) {
      return refundQuestion(income, wage);
    }
    return "Arbeitslohn über "
        + wage
        + " Euro, und die Teilbeträge der Vorsorgepauschale für die Kranken- und"
        + " Pflegeversicherung (§ 39b Abs. 2 Satz 5 Nr. 3 Buchst. b bis d EStG) beim"
        + " Lohnsteuerabzug waren höher als Ihre abziehbaren Vorsorgeaufwendungen nach"
        + " § 10 Abs. 1 Nr. 3 und 3a in Verbindung mit Abs. 4 EStG?";
  }

  private static String refundQuestion(String income, String wage) {
    return "Arbeitslohn über "
        + wage
        + " Euro, und Ihre Beiträge zur Kranken- und Pflegeversicherung (§ 10 Abs. 1 Nr. 3"
        + " EStG) wurden mit mehr als "
        + income
        + " Euro erstattet?";
  }

  /**
   * § 56 sentence 2 EStDV. The versions of 30.06.2024 and later add a "nachversteuerungspflichtiger
   * Betrag im Sinne von § 34a Absatz 3 Satz 3" to the loss carried forward, the versions up to
   * 31.12.2023 name the loss alone.
   */
  private String lossQuestion() {
    String endOfLastYear = "31.12." + (pack.taxYear().value() - 1);
    if (pack.taxYear().value() >= FIRST_YEAR_WITH_RETAINED_PROFIT_RULE) {
      return "Hat das Finanzamt zum "
          + endOfLastYear
          + " einen verbleibenden Verlustvortrag (§ 10d Abs. 4 EStG) oder einen"
          + " nachversteuerungspflichtigen Betrag (§ 34a Abs. 3 Satz 3 EStG) festgestellt?";
    }
    return "Hat das Finanzamt zum "
        + endOfLastYear
        + " einen verbleibenden Verlustvortrag (§ 10d Abs. 4 EStG) festgestellt?";
  }

  private static Field field(List<Field> fields, String id) {
    return fields.stream().filter(field -> field.id().equals(id)).findFirst().orElseThrow();
  }

  /**
   * § 46(2) no. 5 EStG. The versions of 30.06.2022 and 31.12.2022, up to 31.12.2024, name two
   * cases: a one-off payment of § 34 taxed by § 39b(3) sentence 9, and a one-off payment taxed by
   * § 39c(3). From the version of 30.06.2025, it names only § 39c(3), and § 52 has no own rule for
   * it, so § 52(1) applies it from 2025.
   */
  private String specialPaymentQuestion() {
    if (pack.taxYear().value() >= FIRST_YEAR_WITHOUT_REDUCED_PAYROLL_RATE) {
      return "Hat ein Dritter, der Ihnen Arbeitslohn zahlt (§ 38 Abs. 3a EStG), die Lohnsteuer"
          + " für eine Einmalzahlung mit 20 Prozent ermittelt (§ 39c Abs. 3 EStG)?";
    }
    return "Hat Ihr Arbeitgeber eine Einmalzahlung, etwa eine Abfindung, ermäßigt besteuert (§ 39b"
        + " Abs. 3 Satz 9 EStG), oder hat ein Dritter, der Ihnen Arbeitslohn zahlt (§ 38 Abs. 3a"
        + " EStG), die Lohnsteuer für eine Einmalzahlung mit 20 Prozent ermittelt (§ 39c Abs. 3"
        + " EStG)?";
  }

  private static Field question(String id, String source, String label) {
    return Field.required(id, SECTION, source, label, Kind.YES_NO_UNSURE);
  }

  @Override
  public List<ReviewLine> review(Answers answers, List<Expense> expenses) {
    return List.of();
  }
}
