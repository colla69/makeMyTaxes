package io.github.colla69.makemytaxes.core.filing;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.colla69.makemytaxes.core.TaxYear;
import io.github.colla69.makemytaxes.core.form.Answers;
import io.github.colla69.makemytaxes.core.form.Field;
import io.github.colla69.makemytaxes.core.form.FilingCheckForm;
import io.github.colla69.makemytaxes.core.form.Kind;
import io.github.colla69.makemytaxes.core.year.YearPack;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FilingCheckTest {

  private final YearPack pack = YearPack.of(new TaxYear(2022)).orElseThrow();

  private Map<String, String> allNo() {
    return allNo(pack);
  }

  private static Map<String, String> allNo(YearPack yearPack) {
    Map<String, String> answers = new HashMap<>();
    for (Field field : new FilingCheckForm(yearPack).fields()) {
      answers.put(field.id(), Kind.NO);
    }
    return answers;
  }

  @Test
  @DisplayName("§ 46(2) no. 8 EStG: without a duty, a return is a voluntary application")
  void allNoIsVoluntary() {
    var result = FilingCheck.of(pack, new Answers(allNo()));

    assertThat(result.status()).isEqualTo(FilingCheck.Status.VOLUNTARY);
  }

  @ParameterizedTest(name = "{1}")
  @CsvSource({
    "otherIncome, § 46 Abs. 2 Nr. 1 EStG",
    "benefits, § 46 Abs. 2 Nr. 1 EStG",
    "severalEmployers, § 46 Abs. 2 Nr. 2 EStG",
    "healthAllowance, § 46 Abs. 2 Nr. 3 EStG",
    "wageTaxAllowance, § 46 Abs. 2 Nr. 4 EStG",
    "specialPayment, § 46 Abs. 2 Nr. 5 EStG",
    "certificateS, § 46 Abs. 2 Nr. 5a EStG",
    "remarried, § 46 Abs. 2 Nr. 6 EStG",
    "parentsSplit, § 46 Abs. 2 Nr. 4a EStG",
    "spouseAbroad, § 46 Abs. 2 Nr. 7 Buchst. a EStG",
    "treatedAsResident, § 46 Abs. 2 Nr. 7 Buchst. b EStG",
    "lossCarryForward, § 56 Satz 2 EStDV",
    "untaxedCapitalIncome, § 32d Abs. 3 Satz 3 EStG",
    "officeRequest, § 149 Abs. 1 AO"
  })
  void oneYesMakesTheReturnMandatoryAndNamesTheSource(String fieldId, String source) {
    Map<String, String> answers = allNo();
    answers.put(fieldId, Kind.YES);

    var result = FilingCheck.of(pack, new Answers(answers));

    assertThat(result.status()).isEqualTo(FilingCheck.Status.MANDATORY);
    assertThat(result.yes()).singleElement().extracting(FilingCheck.Reason::source).isEqualTo(source);
  }

  @ParameterizedTest(name = "{2}")
  @CsvSource(
      delimiter = '|',
      value = {
        "2022|parentsSplit|§ 46(2) no. 4a d and e EStG, versions 30.06.2022 to 05.11.2026",
        "2026|parentsSplit|§ 46(2) no. 4a d and e EStG, version 05.11.2026",
        "2022|remarried|§ 46(2) no. 6 EStG, versions 30.06.2022 to 05.11.2026",
        "2026|remarried|§ 46(2) no. 6 EStG, version 05.11.2026",
        "2022|treatedAsResident|§ 46(2) no. 7 b EStG, versions 30.06.2022 to 05.11.2026",
        "2026|treatedAsResident|§ 46(2) no. 7 b EStG, version 05.11.2026",
        "2022|lossCarryForward|§ 56 sentence 2 EStDV, version 31.12.2022: a loss carried forward",
        "2024|lossCarryForward|§ 56 sentence 2 EStDV, version 31.12.2024: a loss or a § 34a amount",
        "2022|untaxedCapitalIncome|§ 32d(3) sentence 3 EStG, versions 30.06.2022 to 05.11.2026",
        "2026|untaxedCapitalIncome|§ 32d(3) sentence 3 EStG, version 05.11.2026",
        "2025|healthAllowance|§ 46(2) no. 3 EStG, version 31.12.2023, for 2025",
        "2022|spouseAbroad|§ 46(2) no. 7 a EStG, versions 30.06.2022 to 05.11.2026",
        "2026|spouseAbroad|§ 46(2) no. 7 a EStG, version 05.11.2026",
        "2025|healthRefund|§ 46(2) no. 3 EStG, version 31.12.2025, with § 52(36) sentence 3 EStG,"
            + " for 2025"
      })
  void aYesToANewDutyMakesTheReturnMandatory(int year, String fieldId, String citation) {
    YearPack yearPack = YearPack.of(new TaxYear(year)).orElseThrow();
    Map<String, String> answers = allNo(yearPack);
    answers.put(fieldId, Kind.YES);

    var result = FilingCheck.of(yearPack, new Answers(answers));

    assertThat(result.status()).as(citation).isEqualTo(FilingCheck.Status.MANDATORY);
  }

  @ParameterizedTest
  @CsvSource({
    "parentsSplit",
    "remarried",
    "spouseAbroad",
    "treatedAsResident",
    "lossCarryForward",
    "untaxedCapitalIncome"
  })
  void anUnansweredNewDutyLeavesTheResultOpen(String fieldId) {
    Map<String, String> answers = allNo();
    answers.remove(fieldId);

    var result = FilingCheck.of(pack, new Answers(answers));

    assertThat(result.status()).isEqualTo(FilingCheck.Status.OPEN);
  }

  @Test
  @DisplayName(
      "§ 52(36) sentence 3 EStG, version 31.12.2025: without a source for 2025, both versions of"
          + " § 46(2) no. 3 are asked, and an open new one keeps the result open")
  void the2025CheckAsksBothHealthQuestions() {
    YearPack pack2025 = YearPack.of(new TaxYear(2025)).orElseThrow();
    Map<String, String> answers = allNo(pack2025);
    answers.remove("healthRefund");

    assertThat(label(pack2025, "healthAllowance")).contains("Vorsorgepauschale");
    assertThat(label(pack2025, "healthRefund")).contains("erstattet");
    assertThat(FilingCheck.of(pack2025, new Answers(answers)).status())
        .isEqualTo(FilingCheck.Status.OPEN);
    assertThat(ids(2024)).doesNotContain("healthRefund");
    assertThat(ids(2026)).doesNotContain("healthRefund");
  }

  @Test
  @DisplayName(
      "§ 56 sentence 2 EStDV: the version of 31.12.2023 names the loss alone, the version of"
          + " 30.06.2024 adds the amount of § 34a(3) sentence 3 EStG")
  void theLossQuestionFollowsTheVersionOfTheYear() {
    assertThat(label(YearPack.of(new TaxYear(2023)).orElseThrow(), "lossCarryForward"))
        .contains("31.12.2022")
        .doesNotContain("§ 34a");
    assertThat(label(YearPack.of(new TaxYear(2024)).orElseThrow(), "lossCarryForward"))
        .contains("31.12.2023", "§ 34a Abs. 3 Satz 3 EStG");
  }

  private static String label(YearPack yearPack, String fieldId) {
    return new FilingCheckForm(yearPack).fields().stream()
        .filter(field -> field.id().equals(fieldId))
        .findFirst()
        .orElseThrow()
        .label();
  }

  private static List<String> ids(int year) {
    return new FilingCheckForm(YearPack.of(new TaxYear(year)).orElseThrow())
        .fields().stream().map(Field::id).toList();
  }

  @Test
  void notSureLeavesTheResultOpen() {
    Map<String, String> answers = allNo();
    answers.put("healthAllowance", Kind.UNSURE);

    var result = FilingCheck.of(pack, new Answers(answers));

    assertThat(result.status()).isEqualTo(FilingCheck.Status.OPEN);
    assertThat(result.open()).hasSize(1);
  }

  @Test
  void aMissingAnswerLeavesTheResultOpen() {
    assertThat(FilingCheck.of(pack, new Answers(Map.of())).status())
        .isEqualTo(FilingCheck.Status.OPEN);
  }

  @Test
  void aYesWinsOverNotSure() {
    Map<String, String> answers = allNo();
    answers.put("healthAllowance", Kind.UNSURE);
    answers.put("benefits", Kind.YES);

    assertThat(FilingCheck.of(pack, new Answers(answers)).status())
        .isEqualTo(FilingCheck.Status.MANDATORY);
  }
}
