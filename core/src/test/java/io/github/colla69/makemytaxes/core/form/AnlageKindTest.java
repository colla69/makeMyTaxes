package io.github.colla69.makemytaxes.core.form;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.colla69.makemytaxes.core.TaxYear;
import io.github.colla69.makemytaxes.core.document.DocumentRef;
import io.github.colla69.makemytaxes.core.expense.Evidence;
import io.github.colla69.makemytaxes.core.expense.Expense;
import io.github.colla69.makemytaxes.core.expense.ExpenseTopic;
import io.github.colla69.makemytaxes.core.expense.Money;
import io.github.colla69.makemytaxes.core.expense.Payment;
import io.github.colla69.makemytaxes.core.expense.Purpose;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Anlage Kind. The lines come from the official form "045 - Anlage Kind (2025)", Formular-ID
 * 034025_25, marks 2025AnlKind021NET to 2025AnlKind024NET, September 2025, in
 * {@code law/forms/2025/anlage-kind-2025.pdf}. The rules cite the EStG in the versions of 30.06.2025
 * and 31.12.2025 in {@code law/text/}, which have the same wording for each provision used here.
 */
class AnlageKindTest {

  private static final DocumentRef RECEIPT = new DocumentRef(7, "made-up-kita.pdf");

  private static AnlageKind form(int year) {
    return (AnlageKind) Forms.find(new TaxYear(year), AnlageKind.ID).orElseThrow();
  }

  private static Answers answers(String... pairs) {
    Map<String, String> values = new java.util.HashMap<>();
    for (int i = 0; i < pairs.length; i += 2) {
      values.put(pairs[i], pairs[i + 1]);
    }
    return new Answers(values);
  }

  private static Expense expense(ExpenseTopic topic, String description, DocumentRef document) {
    return new Expense(
        new Payment(LocalDate.of(2025, 3, 10), Money.ofCents(45000)),
        new Purpose(topic, description),
        new Evidence("", document, ""));
  }

  @ParameterizedTest
  @CsvSource({
    "taxId, 4",
    "firstName, 5",
    "birthDate, 6",
    "childBenefit, 6",
    "familyOffice, 7",
    "residence, 8",
    "relation, 10",
    "otherParent, 11",
    "otherParentBirthDate, 11",
    "otherParentPeriod, 11",
    "otherParentAddress, 12",
    "fullAllowances, 39",
    "maintenanceAdvance, 40",
    "fullCareAllowance, 41",
    "registeredWithMe, 45",
    "benefitPaid, 46",
    "otherAdultRegistered, 47",
    "householdCommunity, 48",
    "otherAdultName, 49",
    "otherAdultRelation, 50",
    "childcareRefund, 68",
    "commonHousehold, 69",
    "myHousehold, 70",
    "otherHousehold, 71",
    "childcareShare, 73"
  })
  void eachFieldOfAChildHasTheLineOfTheOfficialForm2025(String fieldId, String line) {
    Field field = form(2025).field(AnlageKind.fieldId(2, fieldId)).orElseThrow();

    assertThat(field.line()).isEqualTo(line);
    assertThat(field.section()).isEqualTo("Kind 2");
  }

  @Test
  void theModuleStartsWithTheYearPack2025() {
    assertThat(Forms.find(new TaxYear(2024), AnlageKind.ID)).isEmpty();
    assertThat(Forms.find(new TaxYear(2025), AnlageKind.ID)).isPresent();
    assertThat(form(2026).field(AnlageKind.fieldId(1, AnlageKind.TAX_ID)).orElseThrow().line())
        .isEmpty();
  }

  @Test
  void eachChildHasItsOwnBlock() {
    List<Field> fields = form(2025).fields(answers(AnlageKind.CHILD_COUNT, "2"));

    assertThat(fields).extracting(Field::section).contains("Kind 1", "Kind 2");
    assertThat(fields).extracting(Field::section).doesNotContain("Kind 3");
  }

  /** § 32(3) EStG: a child counts in the month of its birth and in each later month. */
  @ParameterizedTest
  @CsvSource({"15.05.2025, 8", "01.01.2025, 12", "31.12.2025, 1", "20.07.2019, 12"})
  void aChildCountsFromTheMonthOfItsBirth(String born, int months) {
    Answers answers = answers(AnlageKind.fieldId(1, AnlageKind.BIRTH_DATE), born);

    assertThat(form(2025).notes(answers, List.of()))
        .anyMatch(note -> note.contains("zählt " + months + " von 12 Monaten (§ 32 Abs. 3 EStG)"));
  }

  @Test
  void aChildWhoTurns18IsNamedAsNotCovered() {
    Answers answers = answers(AnlageKind.fieldId(1, AnlageKind.BIRTH_DATE), "10.10.2007");

    assertThat(form(2025).notes(answers, List.of()))
        .anyMatch(note -> note.contains("volljährige Kinder noch nicht ab"));
  }

  /** § 24b(3) EStG: another adult in the household rules out the relief for that time. */
  @Test
  void anotherAdultInTheHouseholdRulesOutTheReliefForSingleParents() {
    Answers answers =
        answers(AnlageKind.fieldId(1, AnlageKind.HOUSEHOLD_COMMUNITY), Kind.YES);

    assertThat(form(2025).notes(answers, List.of()))
        .anyMatch(note -> note.contains("§ 24b Abs. 3 Satz 1 EStG"));
    assertThat(form(2025).notes(answers(), List.of()))
        .noneMatch(note -> note.contains("§ 24b Abs. 3"));
  }

  /** § 24b(3) sentences 2 and 3 EStG: registration is only a presumption that can be disproved. */
  @Test
  void aRegisteredAdultIsOnlyAPresumption() {
    Answers answers =
        answers(AnlageKind.fieldId(1, AnlageKind.OTHER_ADULT_REGISTERED), Kind.YES);

    assertThat(form(2025).notes(answers, List.of()))
        .anyMatch(note -> note.contains("vermutet") && note.contains("§ 24b Abs. 3 Satz 2 und 3"))
        .noneMatch(note -> note.contains("§ 24b Abs. 3 Satz 1"));
  }

  @Test
  void theReviewSaysThatTheAppDoesNotComputeTheComparisonOfSection31() {
    assertThat(form(2025).notes(answers(), List.of()))
        .anyMatch(note -> note.contains("Günstigerprüfung nach § 31 EStG nicht"))
        .anyMatch(note -> note.contains("Kranken- und Pflegeversicherung des Kindes")
            && note.contains("13 bis 38"));
  }

  @Test
  void aChildcareCostGoesOnLine67WithItsReceiptAndTheSumOnLine72() {
    List<ReviewLine> lines =
        form(2025)
            .review(answers(), List.of(expense(ExpenseTopic.CHILDCARE, "Made-up Kita", RECEIPT)));

    assertThat(lines)
        .anySatisfy(
            line -> {
              assertThat(line.line()).isEqualTo("67");
              assertThat(line.value()).isEqualTo("450,00");
              assertThat(line.source()).isEqualTo(new Source.FromDocument(RECEIPT));
            })
        .anySatisfy(
            line -> {
              assertThat(line.line()).isEqualTo("72");
              assertThat(line.value()).isEqualTo("450,00");
            });
  }

  /** § 35a(5) sentence 1 EStG: a cost under § 10(1) no. 5 gets no § 35a reduction. */
  @Test
  void aChildcareCostThatIsAlsoAHouseholdServiceIsNamed() {
    List<Expense> expenses =
        List.of(
            expense(ExpenseTopic.CHILDCARE, "Made-up Kita", RECEIPT),
            expense(ExpenseTopic.HOUSEHOLD_SERVICES, "Made-up Kita again", RECEIPT));

    assertThat(AnlageKind.doubleClaims(expenses))
        .singleElement()
        .satisfies(message -> assertThat(message).contains("§ 35a Abs. 5 Satz 1 EStG"));
    assertThat(AnlageKind.doubleClaims(expenses.subList(0, 1))).isEmpty();
  }

  /**
   * § 33(3) sentence 2 EStG (versions of 30.06.2025 and 31.12.2025): the children that count are
   * those with a claim to Kindergeld or an allowance of § 32(6). A different number is a hint.
   */
  @Test
  void aDifferentNumberOfChildrenFromTheExtraordinaryBurdensIsNamed() {
    Answers kind = answers(AnlageKind.fieldId(1, AnlageKind.FIRST_NAME), "Made-up");

    assertThat(
            AnlageKind.childrenMismatch(kind, answers(ExtraordinaryBurdensForm.CHILDREN, "2"), 2025))
        .hasValueSatisfying(
            message ->
                assertThat(message).contains("Prüfen Sie").contains("§ 33 Abs. 3 Satz 2 EStG"));
    assertThat(
            AnlageKind.childrenMismatch(kind, answers(ExtraordinaryBurdensForm.CHILDREN, "1"), 2025))
        .isEmpty();
  }

  /** § 32(3) EStG: a child born after the tax year does not count in that year. */
  @Test
  void aChildBornAfterTheYearIsNotCountedAgainstTheExtraordinaryBurdens() {
    Answers kind =
        answers(
            AnlageKind.CHILD_COUNT, "2",
            AnlageKind.fieldId(1, AnlageKind.FIRST_NAME), "Made-up",
            AnlageKind.fieldId(2, AnlageKind.FIRST_NAME), "Made-up too",
            AnlageKind.fieldId(2, AnlageKind.BIRTH_DATE), "03.02.2026");

    assertThat(
            AnlageKind.childrenMismatch(kind, answers(ExtraordinaryBurdensForm.CHILDREN, "1"), 2025))
        .isEmpty();
    assertThat(
            AnlageKind.childrenMismatch(kind, answers(ExtraordinaryBurdensForm.CHILDREN, "2"), 2025))
        .isPresent();
  }

  /**
   * § 32(6) sentence 6 EStG: only one parent can get the full allowance. Line 73 of the official
   * Anlage Kind 2025 asks for the split "laut übereinstimmendem Antrag", so the review shows both
   * shares and asks the user to check that they agree. Neither the law nor the form says that the
   * shares sum to 100.
   */
  @Test
  void twoLinkedReturnsShowTheSplitAndAgreeOnTheFullAllowance() {
    String taxId = AnlageKind.fieldId(1, AnlageKind.TAX_ID);
    Answers mine =
        answers(
            taxId, "made-up-id",
            AnlageKind.fieldId(1, AnlageKind.CHILDCARE_SHARE), "60",
            AnlageKind.fieldId(1, AnlageKind.FULL_ALLOWANCES), Kind.YES);
    Answers other =
        answers(
            taxId, "made-up-id",
            AnlageKind.fieldId(1, AnlageKind.CHILDCARE_SHARE), "50",
            AnlageKind.fieldId(1, AnlageKind.FULL_ALLOWANCES), Kind.YES);

    assertThat(
            AnlageKind.agreement(
                mine, other, List.of(expense(ExpenseTopic.CHILDCARE, "Made-up Hort", null))))
        .anyMatch(message -> message.contains("60 %") && message.contains("50 %"))
        .noneMatch(message -> message.contains("100"))
        .anyMatch(message -> message.contains("§ 32 Abs. 6 Satz 6 EStG"))
        .anyMatch(message -> message.contains("450,00"));
  }

  /** Not a tax rule: a share in percent of one limit cannot be more than the whole limit. */
  @Test
  void aShareAbove100IsAnError() {
    Answers answers = answers(AnlageKind.fieldId(1, AnlageKind.CHILDCARE_SHARE), "120");

    assertThat(form(2025).check(answers)).isNotEmpty();
  }

  /**
   * The official Anlage Kind 2025 asks in lines 4 to 10 for the identification number, the first
   * name, the date of birth, the claim to Kindergeld, the residence and the relation of each child.
   * § 32 Abs. 6 Satz 12 and § 24b Abs. 1 Satz 4 EStG make the identification number a condition of
   * the allowances and of the relief for single parents.
   */
  @Test
  void aStartedChildMissesEachMandatoryFieldOfLines4To10() {
    Answers answers =
        answers(
            AnlageKind.CHILD_COUNT, "2",
            AnlageKind.fieldId(2, "familyOffice"), "Made-up Familienkasse");

    assertThat(form(2025).missing(answers))
        .extracting(Field::id)
        .containsExactlyInAnyOrder(
            "child2-taxId",
            "child2-firstName",
            "child2-birthDate",
            "child2-childBenefit",
            "child2-residence",
            "child2-relation");
  }

  @Test
  void aChildWithEachMandatoryFieldMissesNothing() {
    Answers answers =
        answers(
            AnlageKind.fieldId(1, AnlageKind.TAX_ID), "86402715392", // privacy-scan:allow made up
            AnlageKind.fieldId(1, AnlageKind.FIRST_NAME), "Made-up",
            AnlageKind.fieldId(1, AnlageKind.BIRTH_DATE), "01.02.2020",
            AnlageKind.fieldId(1, "childBenefit"), "3.060,00",
            AnlageKind.fieldId(1, "residence"), "01.01.2025–31.12.2025",
            AnlageKind.fieldId(1, "relation"), "1");

    assertThat(form(2025).missing(answers)).isEmpty();
  }

  /** The form is part of every 2025 return and has one child block by default. */
  @Test
  void aReturnWithoutAChildMissesNothing() {
    assertThat(form(2025).missing(answers())).isEmpty();
    assertThat(form(2025).missing(answers(AnlageKind.CHILD_COUNT, "1"))).isEmpty();
  }

  /**
   * § 32 Abs. 6 Satz 14 and § 24b Abs. 1 Satz 6 EStG, version of 30.06.2025: a number given later
   * works backwards, so the review says so and the rest of the return goes on.
   */
  @Test
  void aStartedChildWithoutTheNumberGetsANoteThatALaterNumberWorksBackwards() {
    Answers answers = answers(AnlageKind.fieldId(1, AnlageKind.FIRST_NAME), "Made-up");

    assertThat(form(2025).notes(answers, List.of()))
        .anyMatch(
            note ->
                note.startsWith("Kind 1: Die Identifikationsnummer fehlt")
                    && note.contains("Für ein Kind, das steuerpflichtig ist,")
                    && note.contains("§ 32 Abs. 6 Satz 13, § 24b Abs. 1 Satz 5 EStG")
                    && note.contains("§ 32 Abs. 6 Satz 14, § 24b Abs. 1 Satz 6 EStG"));
    assertThat(form(2025).notes(answers(), List.of()))
        .noneMatch(note -> note.contains("Identifikationsnummer fehlt"));
  }

  /** § 32 Abs. 6 Satz 13 and § 24b Abs. 1 Satz 5 EStG: the app leaves this case out. */
  @Test
  void theNotesNameAChildThatIsNotLiableToTaxAsUncovered() {
    assertThat(form(2025).notes(answers(), List.of()))
        .anyMatch(note -> note.contains("§ 32 Abs. 6 Satz 13, § 24b Abs. 1 Satz 5 EStG"));
  }
}
