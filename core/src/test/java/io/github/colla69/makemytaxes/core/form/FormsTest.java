package io.github.colla69.makemytaxes.core.form;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.colla69.makemytaxes.core.TaxYear;
import io.github.colla69.makemytaxes.core.expense.ExpenseTopic;
import org.junit.jupiter.api.Test;

class FormsTest {

  @Test
  void showsChildcareOnlyInAYearWithAnlageKind() {
    assertThat(Forms.showExpense(new TaxYear(2025), ExpenseTopic.CHILDCARE)).isTrue();
    assertThat(Forms.showExpense(new TaxYear(2022), ExpenseTopic.CHILDCARE)).isFalse();
  }

  @Test
  void showsWorkExpensesAndMedicalCostsButNotHouseholdServices() {
    TaxYear year = new TaxYear(2022);
    assertThat(Forms.showExpense(year, ExpenseTopic.WORK_EQUIPMENT)).isTrue();
    assertThat(Forms.showExpense(year, ExpenseTopic.MEDICAL)).isTrue();
    assertThat(Forms.showExpense(year, ExpenseTopic.HOUSEHOLD_SERVICES)).isFalse();
  }
}
