package io.github.colla69.makemytaxes.app.web;

import io.github.colla69.makemytaxes.app.assistant.AssistantException;
import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter;
import tools.jackson.databind.json.JsonMapper;

/**
 * An answer of the assistant as a stream of JSON lines for the chat panel, while the assistant
 * writes it: {@code {"text": …}} for each part, {@code {"reading": …}} for each source that it
 * reads, and at the end {@code {"done": true}} or {@code {"error": …}}. The lines hold the answer,
 * so nothing here logs them.
 */
final class AnswerLines {

  static final String MEDIA_TYPE = "application/x-ndjson";

  /**
   * Longer than the timeout of Claude Code, so the assistant ends the answer, not the request.
   */
  private static final Duration TIMEOUT = Duration.ofMinutes(6);

  private static final JsonMapper JSON = JsonMapper.builder().build();

  /** One question to the assistant, which tells the lines while it answers. */
  @FunctionalInterface
  interface Question {
    void ask(AnswerLines lines) throws AssistantException;
  }

  private final ResponseBodyEmitter emitter = new ResponseBodyEmitter(TIMEOUT.toMillis());

  /** False after the browser went away. The answer still ends, and the app stores it. */
  private boolean open = true;

  private AnswerLines() {}

  /** Asks the question in its own thread, so the request can send each line at once. */
  static ResponseBodyEmitter start(Question question) {
    AnswerLines lines = new AnswerLines();
    Thread.ofVirtual().start(() -> lines.answer(question));
    return lines.emitter;
  }

  /** A stream with only the error, for a question that the app does not send. */
  static ResponseBodyEmitter failed(String error) {
    AnswerLines lines = new AnswerLines();
    lines.end(Map.of("error", error));
    return lines.emitter;
  }

  /** The next part of the text. */
  void written(String part) {
    send(Map.of("text", part));
  }

  /** The source that the assistant reads now. */
  void reading(String source) {
    send(Map.of("reading", source));
  }

  private void answer(Question question) {
    try {
      question.ask(this);
      end(Map.of("done", true));
    } catch (AssistantException e) {
      end(Map.of("error", "Der Assistent hat nicht geantwortet: " + e.getMessage()));
    } catch (RuntimeException e) {
      // The message can hold any text, so the panel does not show it.
      end(Map.of("error", "Der Assistent hat nicht geantwortet."));
    }
  }

  private synchronized void end(Map<String, Object> line) {
    send(line);
    if (open) {
      emitter.complete();
    }
  }

  private synchronized void send(Map<String, Object> line) {
    if (!open) {
      return;
    }
    try {
      emitter.send(JSON.writeValueAsString(line) + "\n", MediaType.TEXT_PLAIN);
    } catch (IOException | IllegalStateException e) {
      // The browser went away or the request timed out. The answer goes on without it.
      open = false;
    }
  }
}
