package io.github.colla69.makemytaxes.app.assistant;

import io.github.colla69.makemytaxes.app.storage.ChatStore.Message;
import io.github.colla69.makemytaxes.app.storage.HouseholdStore;
import io.github.colla69.makemytaxes.core.expense.ReceiptFields;
import java.util.List;
import java.util.function.Consumer;
import org.springframework.stereotype.Service;

/**
 * The only way to the assistant. The data of a person reaches the assistant only while that
 * person has the assistant turned on.
 */
@Service
public class PersonAssistant {

  private final HouseholdStore household;
  private final Assistant assistant;
  private final ReturnChat chat;

  PersonAssistant(HouseholdStore household, Assistant assistant, ReturnChat chat) {
    this.household = household;
    this.assistant = assistant;
    this.chat = chat;
  }

  public boolean available() {
    return assistant.available();
  }

  /** True if the person of the return turned the assistant on. */
  public boolean onForReturn(long returnId) {
    return household.personOf(returnId).map(household::assistantOn).orElse(false);
  }

  /**
   * The names of the returns that the assistant sees from this return: the open return, and the
   * linked return of the other adult only while both adults have the assistant on.
   */
  public List<String> seenReturns(long returnId) {
    return chat.seenReturns(returnId);
  }

  /**
   * Asks a question about the return, with its context and the conversation so far. The question
   * and the answer join the conversation only if the assistant answers.
   */
  public String askAboutReturn(long returnId, String question) throws AssistantException {
    return askAboutReturn(returnId, question, Assistant.Progress.NONE);
  }

  /**
   * The same as {@link #askAboutReturn(long, String)}, and the caller hears the answer while the
   * assistant writes it. Only the complete answer joins the conversation.
   *
   * @param written hears each part of the text. The parts hold the answer, so it must not log them
   * @param reading hears each source that the assistant reads, such as "liest § 32 EStG"
   */
  public String askAboutReturn(
      long returnId, String question, Consumer<String> written, Consumer<String> reading)
      throws AssistantException {
    return askAboutReturn(returnId, question, progress(written, reading));
  }

  private String askAboutReturn(long returnId, String question, Assistant.Progress progress)
      throws AssistantException {
    ReturnChat.Request request = chat.prepare(returnId, question);
    String answer = ask(request, progress);
    chat.remember(request, answer);
    return answer;
  }

  /**
   * Goes through the whole return step by step, in the order of Mein ELSTER. The request and the
   * answer join the conversation.
   */
  public String walkThroughReturn(long returnId) throws AssistantException {
    return askAboutReturn(returnId, ReturnChat.WALKTHROUGH, Assistant.Progress.NONE);
  }

  /** The walkthrough, and the caller hears the answer as in {@link #askAboutReturn}. */
  public String walkThroughReturn(
      long returnId, Consumer<String> written, Consumer<String> reading)
      throws AssistantException {
    return askAboutReturn(returnId, ReturnChat.WALKTHROUGH, written, reading);
  }

  private static Assistant.Progress progress(Consumer<String> written, Consumer<String> reading) {
    return new Assistant.Progress() {
      @Override
      public void written(String part) {
        written.accept(part);
      }

      @Override
      public void reading(String source) {
        reading.accept(source);
      }
    };
  }

  /**
   * Checks the return for the best legal result within the facts. Each tip has a source, and the
   * tips join the conversation.
   */
  public List<Advice.Tip> adviseOnReturn(long returnId) throws AssistantException {
    ReturnChat.Request request = chat.prepare(returnId, Advice.QUESTION);
    List<Advice.Tip> tips = Advice.tips(ask(request, Assistant.Progress.NONE));
    chat.remember(request.withQuestion(Advice.LABEL), Advice.text(tips));
    return tips;
  }

  /**
   * Reads the fields of a receipt that the user has not stored yet. The file leaves the machine.
   * It does not join the conversation, and the assistant sees no other data of the return.
   *
   * @param extension the extension of the file, such as "pdf", so the assistant knows its type
   */
  public ReceiptFields readReceipt(long returnId, String extension, byte[] content)
      throws AssistantException {
    long personId =
        household
            .personOf(returnId)
            .orElseThrow(() -> new AssistantException("The return does not exist."));
    checkOn(personId);
    ReturnChat.FileAccess file = chat.openFile(returnId, "beleg." + extension, content);
    try {
      return ReceiptReading.fields(
          assistant.ask(ReceiptReading.question(file.file().toString()), file.access()));
    } finally {
      chat.closeDocuments(file.access());
    }
  }

  private String ask(ReturnChat.Request request, Assistant.Progress progress)
      throws AssistantException {
    long personId =
        household
            .personOf(request.returnId())
            .orElseThrow(() -> new AssistantException("The return does not exist."));
    DocumentAccess access = chat.openDocuments(request);
    try {
      checkOn(personId);
      return assistant.ask(request.prompt(), access, progress);
    } finally {
      chat.closeDocuments(access);
    }
  }

  /**
   * The conversation about the return. A message that saw the return of an adult who has the
   * assistant off now stays out, so it neither shows nor reaches the next prompt.
   */
  public List<Message> conversation(long returnId) {
    return chat.conversation(returnId);
  }

  /**
   * Deletes the stored messages of the return, so the next prompt starts a new conversation. The
   * answers of the forms, the documents and the open proposals stay.
   */
  public void clearConversation(long returnId) {
    chat.clear(returnId);
  }

  /** Sends the prompt only if the person turned the assistant on. */
  public String ask(long personId, String prompt) throws AssistantException {
    checkOn(personId);
    return assistant.ask(prompt);
  }

  private void checkOn(long personId) throws AssistantException {
    if (!household.assistantOn(personId)) {
      throw new AssistantException("The assistant is off for this person.");
    }
    if (!assistant.available()) {
      throw new AssistantException("The assistant is not available on this machine.");
    }
  }
}
