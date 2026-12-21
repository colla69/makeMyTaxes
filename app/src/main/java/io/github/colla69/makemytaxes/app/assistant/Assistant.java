package io.github.colla69.makemytaxes.app.assistant;

/**
 * A language model that answers a prompt. Only {@link PersonAssistant} may call it, because it
 * checks first that the person turned the assistant on.
 */
public interface Assistant {

  /** True if the assistant can answer on this machine. The check starts no process. */
  boolean available();

  /** The answer to the prompt. The prompt leaves the machine. The assistant gets no tool. */
  String ask(String prompt) throws AssistantException;

  /**
   * The answer to the prompt. The assistant may read the documents that the access opens, and
   * each document that it reads leaves the machine too.
   */
  String ask(String prompt, DocumentAccess access) throws AssistantException;

  /**
   * The same as {@link #ask(String, DocumentAccess)}, and the progress hears the answer while the
   * assistant writes it. An assistant that cannot stream gives only the complete answer.
   */
  default String ask(String prompt, DocumentAccess access, Progress progress)
      throws AssistantException {
    return ask(prompt, access);
  }

  /**
   * Hears an answer while the assistant writes it. The parts hold the answer, so a progress must
   * not log them or write them to a file.
   */
  interface Progress {

    /** Hears nothing, for a caller that waits for the complete answer. */
    Progress NONE =
        new Progress() {
          @Override
          public void written(String part) {}

          @Override
          public void reading(String source) {}
        };

    /** The next part of the text. */
    void written(String part);

    /** The assistant reads a source, in the words of the panel, such as "liest § 32 EStG". */
    void reading(String source);
  }
}
