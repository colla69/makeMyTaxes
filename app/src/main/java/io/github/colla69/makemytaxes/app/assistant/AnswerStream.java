package io.github.colla69.makemytaxes.app.assistant;

import java.util.Map;
import java.util.Optional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads the output of Claude Code in the format {@code stream-json} with partial messages: one
 * JSON object a line. A line can hold a part of the text, a finished tool call, or the result.
 * The lines hold the prompt and the answer, so nothing here logs them.
 */
final class AnswerStream {

  /** What one line of the stream says. */
  sealed interface Event {}

  /** A part of the text, as the assistant writes it. */
  record Text(String part) implements Event {}

  /** A tool call with its arguments, such as {@code read_provision} for § 32 EStG. */
  record ToolCall(String name, JsonNode input) implements Event {

    /** What the assistant reads, in the words of the panel, such as "liest § 32 EStG". */
    String label() {
      String tool = name.startsWith(MCP_PREFIX) ? name.substring(MCP_PREFIX.length()) : name;
      return switch (tool) {
        case LawTools.READ_PROVISION ->
            "liest " + argument("provision") + " " + lawName(argument("law"));
        case LawTools.READ_GUIDANCE -> "liest " + argument("reference");
        case LawTools.SEARCH_LAW -> "sucht im Recht: " + argument("query");
        case LawTools.READ_OFFICIAL_FORM -> "liest den amtlichen Vordruck " + argument("form");
        case FormTools.READ_FORMS -> "liest die Vordrucke";
        case ReturnStateTool.READ_RETURN -> "liest den Stand der Erklärung";
        case FieldProposals.PROPOSE_VALUES -> "schlägt Werte vor";
        case McpController.READ_DOCUMENT -> "liest einen Beleg";
        case "Read" -> "liest eine Datei";
        default -> "nutzt " + tool;
      };
    }

    private String argument(String key) {
      return input.path(key).asString("").strip();
    }
  }

  /** The complete answer, which ends the stream. */
  record Answer(String text) implements Event {}

  /** The result line says that Claude Code gave no answer, for example after too many turns. */
  record Failure() implements Event {}

  private static final String MCP_PREFIX = McpController.ruleName("");

  private static final Map<String, String> LAW_NAMES =
      Map.of("estg", "EStG", "estdv_1955", "EStDV", "ao_1977", "AO", "solzg_1995", "SolZG");

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private AnswerStream() {}

  /** The event of one line, or empty for a line that the panel does not need. */
  static Optional<Event> event(String line) {
    JsonNode node;
    try {
      node = JSON.readTree(line);
    } catch (JacksonException e) {
      return Optional.empty();
    }
    return switch (node.path("type").asString("")) {
      case "stream_event" -> textPart(node.path("event"));
      case "assistant" -> toolCall(node.path("message").path("content"));
      case "result" -> Optional.of(result(node));
      default -> Optional.empty();
    };
  }

  private static Optional<Event> textPart(JsonNode event) {
    JsonNode delta = event.path("delta");
    if (event.path("type").asString("").equals("content_block_delta")
        && delta.path("type").asString("").equals("text_delta")) {
      return Optional.of(new Text(delta.path("text").asString("")));
    }
    return Optional.empty();
  }

  /** Claude Code writes each finished block of a message as its own line, with the whole input. */
  private static Optional<Event> toolCall(JsonNode content) {
    for (JsonNode block : content) {
      if (block.path("type").asString("").equals("tool_use")) {
        return Optional.of(new ToolCall(block.path("name").asString(""), block.path("input")));
      }
    }
    return Optional.empty();
  }

  private static Event result(JsonNode node) {
    if (node.path("is_error").asBoolean(false) || !node.path("result").isString()) {
      return new Failure();
    }
    return new Answer(node.path("result").asString());
  }

  private static String lawName(String law) {
    return LAW_NAMES.getOrDefault(law, law);
  }
}
