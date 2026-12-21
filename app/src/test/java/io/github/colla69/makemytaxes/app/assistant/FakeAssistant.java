package io.github.colla69.makemytaxes.app.assistant;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** An assistant for tests. It starts no process and sends nothing off the machine. */
public class FakeAssistant implements Assistant {

  private final List<String> prompts = new ArrayList<>();
  private volatile boolean available = true;
  private volatile String answer = "Made-up answer";

  @Override
  public boolean available() {
    return available;
  }

  private volatile Duration delay = Duration.ZERO;

  @Override
  public synchronized String ask(String prompt) throws AssistantException {
    if (!available) {
      throw new AssistantException("The fake assistant is not available.");
    }
    prompts.add(prompt);
    try {
      Thread.sleep(delay);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new AssistantException("The fake assistant stopped.", e);
    }
    return answer;
  }

  /** How long the fake works before it answers, so a test can see the panel while it works. */
  public void setDelay(Duration delay) {
    this.delay = delay;
  }

  public void setAvailable(boolean available) {
    this.available = available;
  }

  public void setAnswer(String answer) {
    this.answer = answer;
  }

  /** A step that runs during a question with documents, as Claude Code would use the access. */
  @FunctionalInterface
  public interface DuringQuestion {
    void run(DocumentAccess access) throws Exception;
  }

  private volatile DuringQuestion duringQuestion = access -> {};

  @Override
  public String ask(String prompt, DocumentAccess access) throws AssistantException {
    try {
      duringQuestion.run(access);
    } catch (Exception e) {
      throw new AssistantException("The step of the fake assistant failed.", e);
    }
    return ask(prompt);
  }

  private volatile List<String> parts = List.of();
  private volatile String beforeTool = "";
  private volatile String source = "";
  private volatile CountDownLatch rest = new CountDownLatch(0);

  /**
   * Answers like Claude Code with a tool: first a text before the tool call, which is not part of
   * the answer, then the source that it reads, then the answer in parts. After the first part it
   * waits for {@link #sendTheRest}, so a test can see the panel between the parts.
   */
  public void answerInParts(String beforeTool, String source, List<String> parts) {
    this.beforeTool = beforeTool;
    this.source = source;
    this.parts = List.copyOf(parts);
    this.rest = new CountDownLatch(1);
  }

  public void sendTheRest() {
    rest.countDown();
  }

  @Override
  public String ask(String prompt, DocumentAccess access, Progress progress)
      throws AssistantException {
    List<String> answerParts = parts;
    if (answerParts.isEmpty()) {
      return ask(prompt, access);
    }
    if (!available) {
      throw new AssistantException("The fake assistant is not available.");
    }
    synchronized (this) {
      prompts.add(prompt);
    }
    progress.written(beforeTool);
    progress.reading(source);
    progress.written(answerParts.getFirst());
    try {
      if (!rest.await(30, TimeUnit.SECONDS)) {
        throw new AssistantException("The test did not send the rest.");
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new AssistantException("The fake assistant stopped.", e);
    }
    answerParts.subList(1, answerParts.size()).forEach(progress::written);
    return String.join("", answerParts);
  }

  public void setDuringQuestion(DuringQuestion duringQuestion) {
    this.duringQuestion = duringQuestion;
  }

  public synchronized List<String> prompts() {
    return List.copyOf(prompts);
  }
}
