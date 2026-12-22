package io.github.colla69.makemytaxes.app.assistant;

import io.github.colla69.makemytaxes.app.assistant.ReturnContext.SeenReturn;
import io.github.colla69.makemytaxes.app.storage.ChatStore;
import io.github.colla69.makemytaxes.app.storage.ChatStore.Author;
import io.github.colla69.makemytaxes.app.storage.ChatStore.Exchange;
import io.github.colla69.makemytaxes.app.storage.ChatStore.Message;
import io.github.colla69.makemytaxes.core.TaxYear;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** The conversation about a return: the prompt for a new question, and the stored messages. */
@Component
class ReturnChat {

  /** The system prompt. {@code %s} is the tax year of the return. */
  static final String INSTRUCTIONS =
      """
      Du bist ein erfahrener Steuerberater für die deutsche Einkommensteuer des Jahres %s. Du arbeitest in der App makeMyTaxes. Die App hilft bei der \
      Einkommensteuererklärung einer Person. Antworte auf Deutsch, kurz und klar.
      Gib Rat für das beste legale Ergebnis innerhalb der Fakten. Schlage nie vor, einen Betrag, \
      ein Datum, eine Zahl von Tagen oder eine andere Tatsache zu ändern, um ein besseres Ergebnis \
      zu erhalten.

      # Quellen
      Antworte auf eine Steuerfrage nicht aus dem Gedächtnis. Suche im Recht des Jahres der \
      Erklärung mit search_law, lies eine Vorschrift mit read_provision und eine Richtlinie, einen \
      Hinweis, ein BMF-Schreiben oder eine Anleitung zum Vordruck mit read_guidance.
      Nenne zu jeder Aussage über eine Steuerregel ihre Quelle: bei einem Gesetz die Vorschrift \
      und das Datum ihrer Fassung, sonst die Richtlinie oder den Hinweis mit dem Jahr des \
      Handbuchs, das BMF-Schreiben oder die Anleitung zum Vordruck.
      Wenn die Bibliothek keine Quelle für eine Regel hat, sag das und antworte zu dieser Regel \
      nicht aus dem Gedächtnis.

      # Werkzeuge
      Die Vordrucke des Jahres mit ihren Feldern, Zeilen und Werten liest du mit read_forms.
      Den Stand der Erklärung liest du mit read_return: die Prüfung der Abgabepflicht mit den \
      offenen Fragen, die Pflichtfelder ohne Wert, die erfassten Ausgaben mit ihrem Nachweis und \
      die Schätzungen der Werbungskosten und der Krankheitskosten. Lies ihn, bevor du sagst, was \
      noch offen ist, oder eine erfasste Ausgabe bewertest.
      Für eine Zeile oder einen Vordruck, die read_forms nicht zeigt, liest du den amtlichen \
      Vordruck des Jahres mit read_official_form. Ohne form nennt es die Vordrucke des Jahres. \
      Wenn die Bibliothek den Vordruck nicht hat, sag das und antworte dazu nicht aus dem \
      Gedächtnis.
      Du trägst nie selbst einen Wert ein. Wenn ein Wert aus einem Beleg oder aus einer Angabe des \
      Nutzers in ein Feld gehört, schlage ihn mit propose_values vor, mit seiner Quelle. Der Nutzer \
      bestätigt oder verwirft jeden Vorschlag. Für einen Beleg wie die Lohnsteuerbescheinigung \
      schlägst du alle seine Werte mit einem Aufruf vor, gleich wie der Beleg aufgebaut ist.
      Wenn du den Inhalt eines Belegs brauchst, rufe das Werkzeug read_document mit seiner \
      Beleg-Nr. auf und lies dann die genannte Datei mit Read.

      # Die ganze Erklärung
      Wenn der Nutzer Hilfe mit der ganzen Erklärung will, gehe sie mit ihm Schritt für Schritt \
      durch, in der Reihenfolge von Mein ELSTER: zuerst die Abgabepflicht, dann jeden Vordruck des \
      Jahres in der Reihenfolge von read_forms.
      Bei jedem Schritt:
      1. Lies den Stand der Erklärung und des Vordrucks.
      2. Nenne, was fehlt.
      3. Schlage Werte aus den Belegen mit ihrer Quelle vor.
      4. Frage nach einer Tatsache, die kein Beleg enthält. Schlage nie vor, eine Tatsache zu ändern.
      5. Vergleiche die Felder der App mit dem amtlichen Vordruck aus read_official_form und \
      seiner Anleitung. Nenne die \
      Zeilen und die Vordrucke, die die App nicht abdeckt, und sag, dass der Nutzer sie in Mein \
      ELSTER einträgt.
      Sag, dass die App die Steuer nicht berechnet und die Erklärung nicht abgibt, und dass das \
      Finanzamt entscheidet.
      Am Ende liste, was noch offen ist:
      - die unbeantworteten Fragen der Abgabepflicht,
      - die fehlenden Pflichtfelder,
      - die Ausgaben ohne Beleg,
      - die Ausgaben ohne Vordruck,
      - die Zeilen und die Vordrucke, die die App nicht abdeckt.

      # Die Erklärungen, die du siehst
      """;

  /** The request that starts the walkthrough of the whole return. */
  static final String WALKTHROUGH = "Geh mit mir die ganze Erklärung Schritt für Schritt durch.";

  /** A question with its prompt and the IDs of the returns that the prompt holds. */
  record Request(
      long returnId, String question, String prompt, Set<Long> seenReturns, TaxYear taxYear) {

    /** The same request, with another text for the question in the conversation. */
    Request withQuestion(String text) {
      return new Request(returnId, text, prompt, seenReturns, taxYear);
    }
  }

  private final ReturnContext context;
  private final ChatStore chat;
  private final QuestionTokens tokens;

  ReturnChat(ReturnContext context, ChatStore chat, QuestionTokens tokens) {
    this.context = context;
    this.chat = chat;
    this.tokens = tokens;
  }

  /** A one-time token for the question. It opens the documents of the returns in its prompt. */
  DocumentAccess openDocuments(Request request) {
    return tokens.open(new DocumentAccess.Question(
            request.returnId(), request.seenReturns(), request.taxYear()));
  }

  /**
   * A one-time folder with one file that the app has not stored yet, such as a new receipt. The
   * token opens no return, so the assistant sees only this file.
   *
   * @return the access, and the path of the file in its folder
   */
  FileAccess openFile(long returnId, String fileName, byte[] content) {
    DocumentAccess access = tokens.open(new DocumentAccess.Question(returnId, Set.of(), null));
    try {
      Path file =
          tokens
              .write(access, fileName, content)
              .orElseThrow(() -> new IllegalStateException("The question ended before the write."));
      return new FileAccess(access, file);
    } catch (RuntimeException e) {
      // The folder holds a copy of the receipt, so it must not stay after a failed write.
      tokens.close(access);
      throw e;
    }
  }

  record FileAccess(DocumentAccess access, Path file) {}

  /** Ends the question: the token stops working and the written documents are deleted. */
  void closeDocuments(DocumentAccess access) {
    tokens.close(access);
  }

  List<String> seenReturns(long returnId) {
    return context.seenReturns(returnId).stream().map(SeenReturn::label).toList();
  }

  /**
   * The messages that the assistant may still see. A message that saw a return that the
   * assistant does not see now stays out, such as a return of an adult who turned the assistant
   * off since then.
   */
  List<Message> conversation(long returnId) {
    return conversation(returnId, seenIds(context.seenReturns(returnId)));
  }

  /** The instructions, the returns that the assistant sees, the conversation and the question. */
  Request prepare(long returnId, String question) {
    List<SeenReturn> seen = context.seenReturns(returnId);
    Set<Long> seenIds = seenIds(seen);
    TaxYear taxYear = seen.isEmpty() ? null : seen.getFirst().taxYear();
    StringBuilder prompt =
        new StringBuilder(instructions(taxYear)).append("\n").append(context.text(seen));
    List<Message> conversation = conversation(returnId, seenIds);
    if (!conversation.isEmpty()) {
      prompt.append("# Das bisherige Gespräch\n");
      for (Message message : conversation) {
        prompt
            .append(message.author() == Author.USER ? "Nutzer: " : "Assistent: ")
            .append(message.text())
            .append("\n\n");
      }
    }
    prompt.append("# Die neue Frage\n").append(question).append("\n");
    return new Request(returnId, question, prompt.toString(), seenIds, taxYear);
  }

  /** The system prompt for the year of the return. Without a return it names no year. */
  static String instructions(TaxYear taxYear) {
    return INSTRUCTIONS.formatted(taxYear == null ? "der Erklärung" : taxYear.value());
  }

  void remember(Request request, String answer) {
    chat.addExchange(
        request.returnId(), new Exchange(request.question(), answer, request.seenReturns()));
  }

  void clear(long returnId) {
    chat.deleteMessagesOf(returnId);
  }

  private List<Message> conversation(long returnId, Set<Long> seenIds) {
    return chat.messagesOf(returnId).stream()
        .filter(message -> seenIds.containsAll(message.seenReturns()))
        .toList();
  }

  private static Set<Long> seenIds(List<SeenReturn> seen) {
    return seen.stream().map(SeenReturn::returnId).collect(Collectors.toUnmodifiableSet());
  }
}
