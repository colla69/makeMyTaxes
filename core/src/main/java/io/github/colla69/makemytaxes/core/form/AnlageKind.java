package io.github.colla69.makemytaxes.core.form;

import static io.github.colla69.makemytaxes.core.form.Field.optional;
import static io.github.colla69.makemytaxes.core.form.Field.required;

import io.github.colla69.makemytaxes.core.GermanFormats;
import io.github.colla69.makemytaxes.core.expense.Expense;
import io.github.colla69.makemytaxes.core.expense.ExpenseTopic;
import io.github.colla69.makemytaxes.core.expense.Money;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Anlage Kind, one block for each child, for a parent who is not assessed jointly. The lines come
 * from the layout of the year, so a year without published forms has no line numbers. The module
 * keeps the facts that the parent enters. It does not compute the allowances, the relief of
 * § 24b EStG or the comparison of § 31 EStG: the tax office does that.
 *
 * <p>The rules cite the EStG in the versions of 30.06.2025 and 31.12.2025, which have the same
 * wording for each provision used here.
 */
public final class AnlageKind implements FormModule {

  public static final String ID = "anlage-kind";

  /** The number of child blocks. */
  public static final String CHILD_COUNT = "childCount";

  public static final String TAX_ID = "taxId";
  public static final String FIRST_NAME = "firstName";
  public static final String BIRTH_DATE = "birthDate";
  public static final String FULL_ALLOWANCES = "fullAllowances";
  public static final String OTHER_ADULT_REGISTERED = "otherAdultRegistered";
  public static final String HOUSEHOLD_COMMUNITY = "householdCommunity";
  public static final String CHILDCARE_SHARE = "childcareShare";

  /** The layout key of the lines that the module does not cover. */
  static final String UNCOVERED = "uncovered";

  static final String CHILDCARE = "Kinderbetreuungskosten";

  private static final int MAX_CHILDREN = 20;

  private static final Pattern ENTRY = Pattern.compile("child(\\d+)-(.+)");

  private record Spec(String id, String label, Kind kind, String help) {}

  private static final String PERIOD = "Zeitraum vom–bis, zum Beispiel 01.01.2025–31.12.2025.";

  private static final String CHILD_BENEFIT = "childBenefit";
  private static final String RESIDENCE = "residence";
  private static final String RELATION = "relation";

  /**
   * The fields that every started child needs: the entries of lines 4 to 10 of the official Anlage
   * Kind 2025 that the app covers. The family office of line 7 and a residence abroad (line 9) are
   * not among them.
   */
  static final Set<String> MANDATORY =
      Set.of(TAX_ID, FIRST_NAME, BIRTH_DATE, CHILD_BENEFIT, RESIDENCE, RELATION);

  /** The fields of one child, in the order of the form. */
  private static final List<Spec> CHILD_FIELDS =
      List.of(
          new Spec(TAX_ID, "Identifikationsnummer des Kindes", Kind.TAX_ID,
              "Voraussetzung für die Freibeträge nach § 32 Abs. 6 EStG und den Entlastungsbetrag"
                  + " nach § 24b EStG (§ 32 Abs. 6 Satz 12, § 24b Abs. 1 Satz 4 EStG). Eine später"
                  + " vergebene Nummer wirkt zurück (§ 32 Abs. 6 Satz 14, § 24b Abs. 1 Satz 6"
                  + " EStG)."),
          new Spec(FIRST_NAME, "Vorname, ggf. abweichender Familienname", Kind.TEXT, ""),
          new Spec(BIRTH_DATE, "Geburtsdatum", Kind.DATE,
              "Ein Kind zählt ab dem Monat seiner Geburt (§ 32 Abs. 3 EStG)."),
          new Spec(CHILD_BENEFIT, "Anspruch auf Kindergeld oder vergleichbare Leistungen (EUR)",
              Kind.MONEY, ""),
          new Spec("familyOffice", "Zuständige Familienkasse", Kind.TEXT, ""),
          new Spec(RESIDENCE, "Wohnsitz im Inland vom–bis, ggf. abweichende Adresse", Kind.TEXT,
              PERIOD),
          new Spec(RELATION, "Kindschaftsverhältnis zu Ihnen", Kind.CHILD_RELATION, ""),
          new Spec("otherParent", "Anderer Elternteil: Name, Vorname", Kind.TEXT, ""),
          new Spec("otherParentBirthDate", "Anderer Elternteil: Geburtsdatum", Kind.DATE, ""),
          new Spec("otherParentPeriod", "Kindschaftsverhältnis zum anderen Elternteil vom–bis",
              Kind.TEXT, PERIOD),
          new Spec("otherParentAddress", "Anderer Elternteil: letzte bekannte Adresse", Kind.TEXT,
              ""),
          new Spec(FULL_ALLOWANCES,
              "Voller Kinderfreibetrag und Freibetrag für Betreuung, Erziehung oder Ausbildung,"
                  + " weil der andere Elternteil seiner Unterhaltspflicht nicht nachkommt oder"
                  + " mangels Leistungsfähigkeit nicht unterhaltspflichtig ist",
              Kind.YES_NO,
              "§ 32 Abs. 6 Satz 6 EStG. Nicht für Zeiten mit Unterhaltsvorschuss (Satz 7)."),
          new Spec("maintenanceAdvance", "Unterhaltsvorschuss gezahlt vom–bis", Kind.TEXT, PERIOD),
          new Spec("fullCareAllowance",
              "Voller Freibetrag für Betreuung, Erziehung oder Ausbildung, weil das minderjährige"
                  + " Kind nicht beim anderen Elternteil gemeldet ist",
              Kind.YES_NO, "§ 32 Abs. 6 Satz 8 EStG. Der andere Elternteil kann nach Satz 9 widersprechen, wenn"
                  + " er Kinderbetreuungskosten trägt oder das Kind regelmäßig in einem nicht"
                  + " unwesentlichen Umfang betreut."),
          new Spec("registeredWithMe", "Entlastungsbetrag: Kind in meiner Wohnung gemeldet vom–bis",
              Kind.TEXT, "§ 24b Abs. 1 EStG. " + PERIOD),
          new Spec("benefitPaid", "Entlastungsbetrag: Kindergeld an mich ausgezahlt vom–bis",
              Kind.TEXT, PERIOD),
          new Spec(OTHER_ADULT_REGISTERED,
              "In meiner Wohnung war eine weitere volljährige Person gemeldet, für die ich keinen"
                  + " Anspruch auf Kindergeld oder Freibeträge habe",
              Kind.YES_NO, "§ 24b Abs. 3 EStG."),
          new Spec(HOUSEHOLD_COMMUNITY,
              "Haushaltsgemeinschaft mit einer weiteren volljährigen Person", Kind.YES_NO,
              "§ 24b Abs. 3 EStG."),
          new Spec("otherAdultName", "Weitere Person: Name, Vorname", Kind.TEXT, ""),
          new Spec("otherAdultRelation",
              "Weitere Person: Verwandtschaftsverhältnis, Beschäftigung oder Tätigkeit", Kind.TEXT,
              ""),
          new Spec("childcareRefund", "Kinderbetreuung: steuerfreier Ersatz oder Erstattungen (EUR)",
              Kind.MONEY, ""),
          new Spec("commonHousehold",
              "Gemeinsamer Haushalt der Elternteile vom–bis, Kind gehörte zum Haushalt vom–bis",
              Kind.TEXT, PERIOD),
          new Spec("myHousehold",
              "Kein gemeinsamer Haushalt der Elternteile vom–bis, Kind gehörte zu meinem Haushalt"
                  + " vom–bis",
              Kind.TEXT, PERIOD),
          new Spec("otherHousehold", "Kind gehörte zum Haushalt des anderen Elternteils vom–bis",
              Kind.TEXT, PERIOD),
          new Spec(CHILDCARE_SHARE,
              "Kinderbetreuung: Aufteilung des Höchstbetrags, mein Anteil in Prozent",
              Kind.WHOLE_NUMBER,
              "Nur wenn die Eltern eine Aufteilung des Höchstbetrags angeben."));

  private final FormLayout layout;
  private final int taxYear;

  public AnlageKind(FormLayout layout, int taxYear) {
    this.layout = layout;
    this.taxYear = taxYear;
  }

  @Override
  public String id() {
    return ID;
  }

  @Override
  public String title() {
    return "Anlage Kind";
  }

  @Override
  public List<Field> fields() {
    return fields(new Answers(java.util.Map.of()));
  }

  @Override
  public List<Field> fields(Answers answers) {
    List<Field> fields = new ArrayList<>();
    fields.add(countField());
    for (int child = 1; child <= childCount(answers); child++) {
      fields.addAll(childFields(child, isStarted(answers, child)));
    }
    return fields;
  }

  /**
   * A child is started when one of its fields has a value. Only a started child has mandatory
   * fields, so a return without a child misses nothing, though the form has one block by default.
   */
  static boolean isStarted(Answers answers, int child) {
    return CHILD_FIELDS.stream().anyMatch(spec -> answers.has(fieldId(child, spec.id())));
  }

  @Override
  public Optional<Field> field(String fieldId) {
    if (fieldId.equals(CHILD_COUNT)) {
      return Optional.of(countField());
    }
    Matcher matcher = ENTRY.matcher(fieldId);
    if (!matcher.matches()) {
      return Optional.empty();
    }
    int child = Integer.parseInt(matcher.group(1));
    if (child < 1 || child > MAX_CHILDREN) {
      return Optional.empty();
    }
    return childFields(child, false).stream().filter(field -> field.id().equals(fieldId)).findFirst();
  }

  /** The ID of a field of one child, for example {@code child2-birthDate}. */
  public static String fieldId(int child, String fieldId) {
    return "child" + child + "-" + fieldId;
  }

  /** The number of child blocks: the answer, at least one. */
  public static int childCount(Answers answers) {
    if (!answers.has(CHILD_COUNT)) {
      return 1;
    }
    long count = answers.wholeNumber(CHILD_COUNT);
    return (int) Math.max(1, Math.min(MAX_CHILDREN, count));
  }

  /**
   * The children that have a name or an identification number, without a child born after the
   * tax year: such a child does not count in the year (§ 32(3) EStG).
   */
  static int namedChildren(Answers answers, int taxYear) {
    int named = 0;
    for (int child = 1; child <= childCount(answers); child++) {
      boolean hasName =
          answers.has(fieldId(child, TAX_ID)) || answers.has(fieldId(child, FIRST_NAME));
      if (hasName && !bornAfter(answers, child, taxYear)) {
        named++;
      }
    }
    return named;
  }

  private static boolean bornAfter(Answers answers, int child, int taxYear) {
    String id = fieldId(child, BIRTH_DATE);
    return answers.has(id) && GermanFormats.parseDate(answers.text(id)).getYear() > taxYear;
  }

  @Override
  public List<String> check(Answers answers) {
    List<String> messages = new ArrayList<>();
    for (int child = 1; child <= childCount(answers); child++) {
      String share = fieldId(child, CHILDCARE_SHARE);
      if (answers.has(share) && answers.wholeNumber(share) > 100) {
        messages.add("Kind " + child + ": Ihr Anteil am Höchstbetrag ist höher als 100 Prozent.");
      }
    }
    return messages;
  }

  /**
   * The answers of each child, then each childcare cost on the line of the total costs and the
   * sum of the costs that this parent bore.
   */
  @Override
  public List<ReviewLine> review(Answers answers, List<Expense> expenses) {
    List<ReviewLine> lines = new ArrayList<>(FormModule.super.review(answers, expenses));
    List<Expense> childcare = childcareCosts(expenses);
    if (childcare.isEmpty()) {
      return lines;
    }
    String section = childCount(answers) == 1 ? "Kind 1: " + CHILDCARE : CHILDCARE;
    Money paid = Money.ofCents(0);
    for (Expense expense : childcare) {
      lines.add(
          new ReviewLine(
              section,
              layout.line("childcareCost"),
              expense.purpose().description()
                  + ", bezahlt am "
                  + GermanFormats.format(expense.payment().paidOn()),
              GermanFormats.format(expense.payment().amount()),
              Source.of(expense.evidence())));
      paid = paid.plus(expense.payment().amount());
    }
    lines.add(
        new ReviewLine(
            section,
            layout.line("childcareBorne"),
            "Von mir getragene Kinderbetreuungskosten",
            GermanFormats.format(paid),
            new Source.Sum()));
    return lines;
  }

  /** What the review must say about this form, beyond its lines. */
  @Override
  public List<String> notes(Answers answers, List<Expense> expenses) {
    List<String> notes = new ArrayList<>();
    notes.add(
        "Die App berechnet die Günstigerprüfung nach § 31 EStG nicht. Das Finanzamt prüft bei der"
            + " Veranlagung, ob das Kindergeld oder die Freibeträge nach § 32 Abs. 6 EStG günstiger"
            + " sind (§ 31 Satz 4 EStG).");
    notes.add(uncovered());
    for (int child = 1; child <= childCount(answers); child++) {
      if (isStarted(answers, child) && !answers.has(fieldId(child, TAX_ID))) {
        notes.add(
            "Kind "
                + child
                + ": Die Identifikationsnummer fehlt. Für ein Kind, das steuerpflichtig ist,"
                + " gibt es ohne sie die Freibeträge nach § 32 Abs. 6 EStG und den"
                + " Entlastungsbetrag nach § 24b EStG nicht (§ 32 Abs. 6 Satz 12, § 24b Abs. 1"
                + " Satz 4 EStG). Ein Kind, das nicht steuerpflichtig ist, wird auf andere"
                + " geeignete Weise identifiziert (§ 32 Abs. 6 Satz 13, § 24b Abs. 1 Satz 5"
                + " EStG). Hat das Kind noch keine Nummer, etwa weil es"
                + " spät im Jahr geboren ist, machen Sie die übrigen Angaben schon: Eine später"
                + " vergebene Nummer wirkt zurück (§ 32 Abs. 6 Satz 14, § 24b Abs. 1 Satz 6"
                + " EStG).");
      }
      monthsNote(answers, child).ifPresent(notes::add);
      if (Kind.YES.equals(answers.text(fieldId(child, HOUSEHOLD_COMMUNITY)))) {
        notes.add(
            "Kind "
                + child
                + ": Sie bilden eine Haushaltsgemeinschaft mit einer weiteren volljährigen Person."
                + " Für diese Zeit gilt der Entlastungsbetrag für Alleinerziehende nicht, außer Sie"
                + " haben für diese Person Anspruch auf Kindergeld oder einen Freibetrag nach § 32"
                + " Abs. 6 EStG (§ 24b Abs. 3 Satz 1 EStG). Die Ausnahme für ein Kind im Dienst nach"
                + " § 32 Abs. 5 EStG prüft die App nicht.");
      } else if (Kind.YES.equals(answers.text(fieldId(child, OTHER_ADULT_REGISTERED)))) {
        notes.add(
            "Kind "
                + child
                + ": Eine weitere volljährige Person ist in Ihrer Wohnung gemeldet. Dann wird eine"
                + " Haushaltsgemeinschaft vermutet. Sie können die Vermutung widerlegen, außer Sie"
                + " leben mit der Person in einer eheähnlichen oder lebenspartnerschaftsähnlichen"
                + " Gemeinschaft (§ 24b Abs. 3 Satz 2 und 3 EStG).");
      }
    }
    List<Expense> childcare = childcareCosts(expenses);
    if (!childcare.isEmpty()) {
      notes.add(
          "Kinderbetreuungskosten zählen nur für ein Kind, das zu Ihrem Haushalt gehört und das"
              + " 14. Lebensjahr noch nicht vollendet hat oder wegen einer vor Vollendung des 25."
              + " Lebensjahres eingetretenen Behinderung außerstande ist, sich selbst zu unterhalten"
              + " (§ 10 Abs. 1 Nr. 5 EStG, für ältere Fälle mit § 52 Abs. 18 Satz 3 EStG). Den"
              + " abziehbaren Betrag berechnet das Finanzamt.");
      if (childCount(answers) > 1) {
        notes.add(
            "Die Kinderbetreuungskosten sind noch keinem Kind zugeordnet. Tragen Sie jede Ausgabe"
                + " in Mein ELSTER bei dem Kind ein, für das Sie sie bezahlt haben.");
      }
    }
    notes.addAll(doubleClaims(expenses));
    return notes;
  }

  private String uncovered() {
    String lines = layout.line(UNCOVERED);
    return "Die App deckt diese Angaben noch nicht ab. Tragen Sie sie bei Bedarf selbst ein:"
        + " Wohnsitz im Ausland, anderer Elternteil im Ausland, durch Tod erloschenes"
        + " Kindschaftsverhältnis, nicht zu ermittelnder Wohnsitz des anderen Elternteils, Angaben"
        + " für ein volljähriges Kind, Riester-Kinderzulage, Beiträge zur Kranken- und"
        + " Pflegeversicherung des Kindes, Übertragung auf Stief- oder Großeltern, Anlage K,"
        + " Zusammenveranlagung, Sonderbedarf bei Berufsausbildung, Schulgeld, Pauschbeträge für"
        + " Menschen mit Behinderung und für Hinterbliebene, Fahrtkostenpauschale"
        + (lines.isEmpty() ? "." : " (Zeilen " + lines + ").")
        + " Ein Kind, das nicht steuerpflichtig ist, wird statt durch die Identifikationsnummer in"
        + " anderer geeigneter Weise identifiziert (§ 32 Abs. 6 Satz 13, § 24b Abs. 1 Satz 5 EStG)."
        + " Diesen Fall deckt die App nicht ab.";
  }

  /** § 32(3) EStG: a child counts from the month of its birth, and while it is under 18. */
  private Optional<String> monthsNote(Answers answers, int child) {
    String id = fieldId(child, BIRTH_DATE);
    if (!answers.has(id)) {
      return Optional.empty();
    }
    LocalDate born = GermanFormats.parseDate(answers.text(id));
    String name = "Kind " + child + ": ";
    if (born.getYear() > taxYear) {
      return Optional.of(name + "Das Kind ist erst nach " + taxYear + " geboren und zählt nicht.");
    }
    if (!born.plusYears(18).isAfter(LocalDate.of(taxYear, 12, 31))) {
      return Optional.of(
          name
              + "Das Kind ist "
              + taxYear
              + " volljährig oder wird es. Die App deckt volljährige Kinder noch nicht ab (§ 32"
              + " Abs. 3 und 4 EStG).");
    }
    int months = monthsCounted(born, taxYear);
    return Optional.of(
        name
            + "Das Kind zählt "
            + months
            + " von 12 Monaten (§ 32 Abs. 3 EStG)."
            + (months < 12
                ? " Für jeden Monat, in dem es nicht zählt, ermäßigen sich die Freibeträge um ein"
                    + " Zwölftel (§ 32 Abs. 6 Satz 5 EStG)."
                : ""));
  }

  /**
   * The months of the year in which a child under 18 counts: from the month of its birth (§ 32(3)
   * EStG). The caller handles a child who turns 18.
   */
  static int monthsCounted(LocalDate born, int taxYear) {
    return born.getYear() < taxYear ? 12 : 13 - born.getMonthValue();
  }

  /**
   * § 35a(5) sentence 1 EStG: a cost that falls under § 10(1) no. 5 EStG gets no reduction of
   * § 35a. A household service with the same receipt, or with the same amount on the same day as a
   * childcare cost, is the same cost claimed twice.
   */
  static List<String> doubleClaims(List<Expense> expenses) {
    List<String> messages = new ArrayList<>();
    for (Expense care : childcareCosts(expenses)) {
      for (Expense service : expenses) {
        if (service.purpose().topic() == ExpenseTopic.HOUSEHOLD_SERVICES && sameCost(care, service)) {
          messages.add(
              "„"
                  + service.purpose().description()
                  + "“ steht als Kinderbetreuung und als haushaltsnahe Dienstleistung. Für Kosten,"
                  + " die unter § 10 Abs. 1 Nr. 5 EStG fallen, gibt es keine Steuerermäßigung nach"
                  + " § 35a EStG (§ 35a Abs. 5 Satz 1 EStG). Löschen Sie die Ausgabe bei den"
                  + " haushaltsnahen Aufwendungen.");
        }
      }
    }
    return messages;
  }

  private static boolean sameCost(Expense care, Expense service) {
    if (care.evidence().document() != null
        && Objects.equals(care.evidence().document(), service.evidence().document())) {
      return true;
    }
    return care.payment().equals(service.payment());
  }

  /**
   * § 33(3) sentence 2 EStG: the children of the Anlage Außergewöhnliche Belastungen are those with
   * a claim to Kindergeld or to an allowance of § 32(6). The app cannot check that claim, so a
   * different number from Anlage Kind is a hint to check, not an error.
   */
  public static Optional<String> childrenMismatch(Answers kind, Answers burdens, int taxYear) {
    if (!burdens.has(ExtraordinaryBurdensForm.CHILDREN)) {
      return Optional.empty();
    }
    long stated = burdens.wholeNumber(ExtraordinaryBurdensForm.CHILDREN);
    int named = namedChildren(kind, taxYear);
    if (stated == named) {
      return Optional.empty();
    }
    return Optional.of(
        "Die Anlage Außergewöhnliche Belastungen nennt "
            + stated
            + " Kinder, die Anlage Kind "
            + named
            + " im Jahr "
            + taxYear
            + ". Prüfen Sie die Zahl: Es zählen die Kinder, für die Sie Anspruch auf Kindergeld"
            + " oder einen Freibetrag nach § 32 Abs. 6 EStG haben (§ 33 Abs. 3 Satz 2 EStG).");
  }

  /**
   * The entries on which the two linked returns of one year must agree, for each child that both
   * name with the same identification number: the split of the childcare limit (line 73) and the
   * full allowances (line 39), which only one parent can claim. It also names the childcare costs
   * of the other return, since line 67 asks for the costs of both parents.
   */
  public static List<String> agreement(
      Answers mine, Answers other, List<Expense> otherExpenses) {
    List<String> messages = new ArrayList<>();
    for (int child = 1; child <= childCount(mine); child++) {
      String taxId = mine.text(fieldId(child, TAX_ID));
      if (taxId.isEmpty()) {
        continue;
      }
      for (int match = 1; match <= childCount(other); match++) {
        if (taxId.equals(other.text(fieldId(match, TAX_ID)))) {
          messages.addAll(agreeOn(mine, child, other, match));
        }
      }
    }
    Money otherCare = Money.ofCents(0);
    for (Expense expense : childcareCosts(otherExpenses)) {
      otherCare = otherCare.plus(expense.payment().amount());
    }
    if (otherCare.isPositive()) {
      messages.add(
          "Die verknüpfte Erklärung hat Kinderbetreuungskosten von "
              + GermanFormats.format(otherCare)
              + " EUR. Die Gesamtaufwendungen der Eltern umfassen die Kosten beider Eltern.");
    }
    return messages;
  }

  private static List<String> agreeOn(Answers mine, int child, Answers other, int match) {
    List<String> messages = new ArrayList<>();
    String name = "Kind " + child + ": ";
    String myShare = mine.text(fieldId(child, CHILDCARE_SHARE));
    String otherShare = other.text(fieldId(match, CHILDCARE_SHARE));
    if (!myShare.isEmpty() || !otherShare.isEmpty()) {
      messages.add(
          name
              + "Aufteilung des Höchstbetrags: Ihr Anteil "
              + (myShare.isEmpty() ? "fehlt" : myShare + " %")
              + ", Anteil in der verknüpften Erklärung "
              + (otherShare.isEmpty() ? "fehlt" : otherShare + " %")
              + ". Prüfen Sie, ob beide Erklärungen dieselbe Aufteilung angeben.");
    }
    if (Kind.YES.equals(mine.text(fieldId(child, FULL_ALLOWANCES)))
        && Kind.YES.equals(other.text(fieldId(match, FULL_ALLOWANCES)))) {
      messages.add(
          name
              + "Beide Erklärungen beantragen den vollen Kinderfreibetrag. Nur ein Elternteil kann"
              + " ihn erhalten (§ 32 Abs. 6 Satz 6 EStG).");
    }
    return messages;
  }

  static List<Expense> childcareCosts(List<Expense> expenses) {
    return expenses.stream()
        .filter(expense -> expense.purpose().topic() == ExpenseTopic.CHILDCARE)
        .toList();
  }

  private Field countField() {
    return optional(CHILD_COUNT, "Kinder", "", "Zahl der Kinder", Kind.WHOLE_NUMBER)
        .withHelp(
            "Für jedes Kind füllt die App eine eigene Anlage Kind aus. Speichern Sie die Zahl,"
                + " dann erscheint ein Block je Kind.");
  }

  private List<Field> childFields(int child, boolean started) {
    List<Field> fields = new ArrayList<>();
    for (Spec spec : CHILD_FIELDS) {
      String line = layout.line(spec.id());
      Field field =
          started && MANDATORY.contains(spec.id())
              ? required(spec.id(), "", line, spec.label(), spec.kind())
              : optional(spec.id(), "", line, spec.label(), spec.kind());
      if (!spec.help().isEmpty()) {
        field = field.withHelp(spec.help());
      }
      fields.add(field.inEntry(fieldId(child, spec.id()), "Kind " + child));
    }
    return fields;
  }
}
