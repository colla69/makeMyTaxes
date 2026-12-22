package io.github.colla69.makemytaxes.app.assistant;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Art. 97 § 36 Abs. 3 EGAO extends the period of § 149 Abs. 2 Satz 1 AO for the tax years 2020
 * and 2021 (Nr. 3 a, ten months), 2022 (nine months) and 2023 (eight months). It extends no later
 * year.
 */
class ReturnStateToolDeadlineTest {

  @ParameterizedTest
  @ValueSource(ints = {2020, 2021, 2022, 2023})
  void theExtendedYearsCiteTheEgao(int year) {
    assertEquals(
        "§ 149 Abs. 2 AO, Art. 97 § 36 Abs. 3 EGAO, § 108 Abs. 3 AO",
        ReturnStateTool.mandatoryDeadlineSources(year));
  }

  @ParameterizedTest
  @ValueSource(ints = {2019, 2024, 2025, 2026})
  void theOtherYearsCiteOnlyTheAo(int year) {
    assertEquals(
        "§ 149 Abs. 2 AO, § 108 Abs. 3 AO", ReturnStateTool.mandatoryDeadlineSources(year));
  }
}
