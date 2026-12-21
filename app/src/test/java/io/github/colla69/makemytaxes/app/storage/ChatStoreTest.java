package io.github.colla69.makemytaxes.app.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.colla69.makemytaxes.app.storage.ChatStore.Exchange;
import io.github.colla69.makemytaxes.app.storage.ChatStore.Message;
import io.github.colla69.makemytaxes.core.TaxYear;
import io.github.colla69.makemytaxes.core.form.Answers;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** The stored conversation of a return. */
@SpringBootTest
class ChatStoreTest {

  @TempDir static Path databaseFolder;

  @Autowired private HouseholdStore household;

  @Autowired private ChatStore chat;

  @DynamicPropertySource
  static void databaseProperties(DynamicPropertyRegistry registry) {
    registry.add("makemytaxes.database.path", () -> databaseFolder.resolve("chat.db").toString());
    registry.add("makemytaxes.database.passphrase", () -> "made-up-test-passphrase");
  }

  @Test
  void deletingTheMessagesOfAReturnKeepsTheMessagesOfAnotherReturn() {
    long cleared = addReturn();
    long other = addReturn();
    chat.addExchange(cleared, new Exchange("Made-up question", "Made-up answer", Set.of(cleared)));
    chat.addExchange(other, new Exchange("Other question", "Other answer", Set.of(other)));

    chat.deleteMessagesOf(cleared);

    assertTrue(chat.messagesOf(cleared).isEmpty());
    List<String> kept = chat.messagesOf(other).stream().map(Message::text).toList();
    assertEquals(List.of("Other question", "Other answer"), kept);
  }

  private long addReturn() {
    String name = "Made-up " + UUID.randomUUID();
    household.addPerson(name, new Answers(Map.of()));
    long personId =
        household.persons().stream()
            .filter(person -> person.name().equals(name))
            .findFirst()
            .orElseThrow()
            .id();
    return household.addReturn(personId, new TaxYear(2022));
  }
}
