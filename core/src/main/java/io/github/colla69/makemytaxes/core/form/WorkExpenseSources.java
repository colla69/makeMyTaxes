package io.github.colla69.makemytaxes.core.form;

/**
 * The legal sources of the rates that the {@link WorkExpenseEstimate} uses. Until 2025, § 9(1)
 * sentence 3 no. 4 sentence 8 EStG sets the higher rate from the 21st km. From 2026, sentence 2
 * sets one rate from the first km. From 2023, § 52(6) sentence 13 EStG applies the daily home
 * office amount of § 4(5) no. 6c, with other days ({@link HomeOfficeDay}). From 2026, § 9a
 * sentence 3 EStG counts union fees in addition to the employee lump sum.
 */
public record WorkExpenseSources(
    Commute commute, String homeOffice, String homeOfficeDays, boolean unionFeesBesideLumpSum) {

  /** The source of the commute rates, and whether one rate applies from the first km. */
  public record Commute(String source, boolean oneRate) {}

  public static WorkExpenseSources of(int year) {
    Commute commute =
        year >= 2026
            ? new Commute("§ 9 Abs. 1 Satz 3 Nr. 4 Satz 2 EStG", true)
            : new Commute("§ 9 Abs. 1 Satz 3 Nr. 4 Satz 2 und 8 EStG", false);
    String homeOffice =
        year >= 2023
            ? "§ 4 Abs. 5 Satz 1 Nr. 6c Satz 1 und 2 EStG"
            : "§ 4 Abs. 5 Satz 1 Nr. 6b Satz 4 EStG";
    return new WorkExpenseSources(commute, homeOffice, homeOfficeDays(year), year >= 2026);
  }

  /**
   * The forms of 2023 to 2025 put the days of no. 6c sentence 1 on one line of Anlage N and the
   * days of sentence 2 on the next line, which the app does not cover: lines 61 and 62 in 2023 and
   * 2024, lines 58 and 59 in 2025. Other years have no such lines here.
   */
  private static String homeOfficeDays(int year) {
    return switch (year) {
      case 2023, 2024 -> homeOfficeDaysOnLines("61", "62");
      case 2025 -> homeOfficeDaysOnLines("58", "59");
      default -> HomeOfficeDay.reviewText(year);
    };
  }

  private static String homeOfficeDaysOnLines(String line, String lineWithoutWorkplace) {
    return "Tag überwiegend zu Hause ohne Besuch der ersten Tätigkeitsstätte (Anlage N Zeile "
        + line
        + "; Tage ohne dauerhaft anderen Arbeitsplatz gehören in Zeile "
        + lineWithoutWorkplace
        + ", die die App nicht abdeckt)";
  }
}
