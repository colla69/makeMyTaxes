package io.github.colla69.makemytaxes.core.form;

import io.github.colla69.makemytaxes.core.year.YearPack;
import java.util.List;
import java.util.Map;

/**
 * The forms of 2025: ESt 1 A, Anlage N and Anlage Vorsorgeaufwand, with the lines of 2025. The
 * sources are named in {@code Definition2025Test}. The sections are the ones of 2022, except the
 * home office help of Anlage N, which follows the rule of 2025.
 */
final class Definition2025 {

  private static final Map<String, String> MAIN_LINES =
      Map.ofEntries(
          Map.entry("taxNumber", "4"),
          Map.entry("taxOffice", "5"),
          Map.entry("taxId", "8"),
          Map.entry("birthDate", "8"),
          Map.entry("lastName", "9"),
          Map.entry("firstName", "10"),
          Map.entry("occupation", "12"),
          Map.entry("street", "13"),
          Map.entry("houseNumber", "14"),
          Map.entry("postalCode", "15"),
          Map.entry("city", "16"),
          Map.entry("iban", "30"),
          Map.entry("benefits", "35"),
          Map.entry("notes", "37"));

  /**
   * The name and the period of the employment have no line on Anlage N. Lines 31 to 33 split the
   * distance by the means of transport. The help of the field names the line for each choice.
   */
  private static final Map<String, String> ANLAGE_N_LINES =
      Map.ofEntries(
          Map.entry("taxClass", "4"),
          Map.entry("grossWage", "5"),
          Map.entry("wageTax", "6"),
          Map.entry("solidarity", "7"),
          Map.entry("churchTax", "8"),
          Map.entry("shortTimeWork", "20"),
          Map.entry("workplace", "27"),
          Map.entry("commuteDays", "29"),
          Map.entry("commuteKm", "30"),
          Map.entry("commuteTransport", "31 bis 33"),
          Map.entry("employerCommute", "51"),
          Map.entry("WORK_ASSOCIATIONS", "53"),
          Map.entry("WORK_EQUIPMENT", "54"),
          Map.entry("homeOfficeDays", "58"),
          Map.entry("WORK_TRAINING", "60"),
          Map.entry("WORK_OTHER", "62"));

  /**
   * Anlage Kind 2025, marks 2025AnlKind021NET to 2025AnlKind024NET, September 2025. The source is
   * named in {@code AnlageKindTest}.
   */
  static final Map<String, String> ANLAGE_KIND_LINES =
      Map.ofEntries(
          Map.entry(AnlageKind.TAX_ID, "4"),
          Map.entry(AnlageKind.FIRST_NAME, "5"),
          Map.entry(AnlageKind.BIRTH_DATE, "6"),
          Map.entry("childBenefit", "6"),
          Map.entry("familyOffice", "7"),
          Map.entry("residence", "8"),
          Map.entry("relation", "10"),
          Map.entry("otherParent", "11"),
          Map.entry("otherParentBirthDate", "11"),
          Map.entry("otherParentPeriod", "11"),
          Map.entry("otherParentAddress", "12"),
          Map.entry(AnlageKind.FULL_ALLOWANCES, "39"),
          Map.entry("maintenanceAdvance", "40"),
          Map.entry("fullCareAllowance", "41"),
          Map.entry("registeredWithMe", "45"),
          Map.entry("benefitPaid", "46"),
          Map.entry(AnlageKind.OTHER_ADULT_REGISTERED, "47"),
          Map.entry(AnlageKind.HOUSEHOLD_COMMUNITY, "48"),
          Map.entry("otherAdultName", "49"),
          Map.entry("otherAdultRelation", "50"),
          Map.entry("childcareCost", "67"),
          Map.entry("childcareRefund", "68"),
          Map.entry("commonHousehold", "69"),
          Map.entry("myHousehold", "70"),
          Map.entry("otherHousehold", "71"),
          Map.entry("childcareBorne", "72"),
          Map.entry(AnlageKind.CHILDCARE_SHARE, "73"),
          Map.entry(AnlageKind.UNCOVERED, "9, 13 bis 38, 42 bis 44 und 51 bis 66"));

  private Definition2025() {}

  static YearDefinition of(YearPack pack) {
    WageTaxCertificate certificate = WageTaxCertificate2025.LAYOUT;
    return new YearDefinition(
        pack,
        certificate,
        Map.of(
            AnlageKind.ID,
            new FormLayout(List.of(), ANLAGE_KIND_LINES, certificate),
            MainForm.ID,
            new FormLayout(
                List.of(Sections.GENERAL, Sections.BANK, Sections.BENEFITS, Sections.NOTES),
                MAIN_LINES,
                certificate),
            AnlageN.ID,
            new FormLayout(
                List.of(Sections.EMPLOYER, Sections.WORK_2025), ANLAGE_N_LINES, certificate),
            AnlageVorsorgeaufwand.ID,
            new FormLayout(
                List.of(Sections.SOCIAL_INSURANCE, Sections.PRIVATE_HEALTH),
                Map.of(),
                certificate)),
        true);
  }
}
