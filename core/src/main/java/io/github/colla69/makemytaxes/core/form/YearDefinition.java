package io.github.colla69.makemytaxes.core.form;

import io.github.colla69.makemytaxes.core.TaxYear;
import io.github.colla69.makemytaxes.core.year.YearPack;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * The forms of one tax year: the sections of each form, the line of each field and the layout of
 * the Lohnsteuerbescheinigung. The year pack holds the legal values. A year without a definition
 * has no forms yet.
 *
 * @param linesKnown false while the official forms of the year are not published: then no field has
 *     a line, and the form says so
 */
public record YearDefinition(
    YearPack pack,
    WageTaxCertificate certificate,
    Map<String, FormLayout> layouts,
    boolean linesKnown) {

  private static final Map<Integer, Function<YearPack, YearDefinition>> DEFINITIONS =
      Map.of(
          2022, Definition2022::of,
          2023, Definition2023::of,
          2024, Definition2024::of,
          2025, Definition2025::of,
          2026, Definition2026::of);

  public static Optional<YearDefinition> of(TaxYear taxYear) {
    return Optional.ofNullable(DEFINITIONS.get(taxYear.value()))
        .flatMap(definition -> YearPack.of(taxYear).map(definition));
  }

  /** The form modules in the order of the tabs. */
  public List<FormModule> forms() {
    List<FormModule> forms = new ArrayList<>();
    forms.add(new FilingCheckForm(pack));
    forms.add(new MainForm(layouts.get(MainForm.ID)));
    forms.add(new AnlageN(pack, layouts.get(AnlageN.ID)));
    forms.add(new AnlageVorsorgeaufwand(layouts.get(AnlageVorsorgeaufwand.ID)));
    // Anlage Kind starts with the year pack 2025, so earlier years have no such module.
    if (layouts.containsKey(AnlageKind.ID)) {
      forms.add(new AnlageKind(layouts.get(AnlageKind.ID), pack.taxYear().value()));
    }
    forms.add(new HouseholdServicesForm());
    forms.add(new ExtraordinaryBurdensForm());
    return List.copyOf(forms);
  }

  public Interview interview() {
    return new Interview(
        certificate, pack.taxYear().value(), new FilingCheckForm(pack).fields());
  }
}
