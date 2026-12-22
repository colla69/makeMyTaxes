package io.github.colla69.makemytaxes.app.assistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.colla69.makemytaxes.core.TaxYear;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.support.ResourcePropertySource;

/**
 * Runs small shell scripts in place of Claude Code, so the handling of the process is tested
 * without Claude Code and without the network.
 */
class ClaudeCodeAssistantTest {

  /** The result line of the stream. The argument of printf is the answer. */
  private static final String RESULT =
      "printf '{\"type\":\"result\",\"subtype\":\"success\",\"is_error\":false,\"result\":\"%s\"}\\n' ";

  @TempDir Path folder;

  /**
   * A made-up stream in the shape that Claude Code writes: a text, a call of a law tool, the
   * answer in two parts and the result line, with lines that the panel does not need in between.
   */
  @Test
  void theStreamGivesTheTextPartsInOrderTheToolCallAndTheCompleteAnswer() throws Exception {
    Path stream = Path.of(getClass().getResource("/assistant/made-up-stream.jsonl").toURI());
    ClaudeCodeAssistant assistant =
        withScript("cat > /dev/null; cat '" + stream + "'", Duration.ofSeconds(10));
    List<String> heard = new ArrayList<>();

    String answer =
        assistant.ask(
            "Made-up question",
            null,
            new Assistant.Progress() {
              @Override
              public void written(String part) {
                heard.add("text: " + part);
              }

              @Override
              public void reading(String source) {
                heard.add("reading: " + source);
              }
            });

    assertEquals(
        List.of(
            "text: Ich lese ",
            "text: die Vorschrift.",
            "reading: liest § 32 EStG",
            "text: Made-up answer",
            "text:  in two parts."),
        heard);
    assertEquals("Made-up answer in two parts.", answer);
  }

  @Test
  void aResultWithAnErrorGivesNoAnswer() throws IOException {
    ClaudeCodeAssistant assistant =
        withScript(
            "cat > /dev/null; echo '{\"type\":\"result\",\"subtype\":\"error_max_turns\",\"is_error\":true}'",
            Duration.ofSeconds(10));

    assertThrows(AssistantException.class, () -> assistant.ask("Made-up question"));
  }

  @Test
  void aStreamWithoutAResultGivesNoAnswer() throws IOException {
    ClaudeCodeAssistant assistant =
        withScript("cat > /dev/null; echo 'Made-up line that is no JSON'", Duration.ofSeconds(10));

    assertThrows(AssistantException.class, () -> assistant.ask("Made-up question"));
  }

  @Test
  void claudeCodeWritesItsOutputAsAStreamWithPartialMessages() throws IOException {
    List<String> command = withScript("true", Duration.ofSeconds(1)).command(folder, null);

    assertEquals("stream-json", command.get(command.indexOf("--output-format") + 1));
    assertTrue(command.contains("--verbose"), "print mode needs it for stream-json");
    assertTrue(command.contains("--include-partial-messages"));
  }

  @Test
  void theAnswerIsWhatTheProcessWrites() throws Exception {
    ClaudeCodeAssistant assistant = withScript(RESULT + "\"$(cat)\"", Duration.ofSeconds(10));

    assertEquals("Made-up question", assistant.ask("Made-up question\n"));
  }

  @Test
  void aLongPromptReachesTheProcessWhole() throws Exception {
    ClaudeCodeAssistant assistant = withScript(RESULT + "\"$(wc -c)\"", Duration.ofSeconds(10));
    String prompt = "x".repeat(1_000_000);

    assertEquals("1000000", assistant.ask(prompt));
  }

  @Test
  void anErrorOfTheProcessGivesNoAnswer() throws IOException {
    ClaudeCodeAssistant assistant = withScript("cat > /dev/null; exit 3", Duration.ofSeconds(10));

    AssistantException error =
        assertThrows(AssistantException.class, () -> assistant.ask("Made-up question"));
    assertTrue(error.getMessage().contains("3"));
  }

  @Test
  void aProcessThatDoesNotReadTheLongPromptStopsAtTheTimeout() throws IOException {
    ClaudeCodeAssistant assistant = withScript("exec sleep 30", Duration.ofSeconds(1));
    String prompt = "x".repeat(1_000_000);

    long start = System.nanoTime();
    assertThrows(AssistantException.class, () -> assistant.ask(prompt));
    assertTrue(Duration.ofNanos(System.nanoTime() - start).toSeconds() < 10, "stops at the timeout");
  }

  @Test
  void withoutAnAccessClaudeCodeGetsNoTool() throws IOException {
    List<String> command = withScript("true", Duration.ofSeconds(1)).command(folder, null);

    assertEquals("", command.get(command.indexOf("--tools") + 1));
    assertFalse(command.contains("--mcp-config"));
    assertFalse(command.contains("--allowedTools"));
  }

  @Test
  void withAnAccessClaudeCodeGetsOnlyTheToolsOfTheAppPlusReadInTheFolderOfTheQuestion()
      throws IOException {
    Path question = folder.resolve("question");
    DocumentAccess access = access(question);

    List<String> command = withScript("true", Duration.ofSeconds(1)).command(folder, access);

    assertEquals("Read", command.get(command.indexOf("--tools") + 1));
    assertEquals(
        question.resolve("mcp.json").toString(), command.get(command.indexOf("--mcp-config") + 1));
    int allowed = command.indexOf("--allowedTools");
    assertEquals(
        List.of(
            "mcp__makemytaxes__read_document",
            "mcp__makemytaxes__read_forms",
            "mcp__makemytaxes__read_return",
            "mcp__makemytaxes__propose_values",
            "mcp__makemytaxes__search_law",
            "mcp__makemytaxes__read_provision",
            "mcp__makemytaxes__read_guidance",
            "mcp__makemytaxes__read_official_form",
            "Read(/" + question.resolve("documents") + "/**)"),
        command.subList(allowed + 1, command.size()));
    assertTrue(command.contains("--strict-mcp-config"));
    assertFalse(String.join(" ", command).contains("made-up-token"), "the token is not on the command line");
  }

  @Test
  void withAnAccessClaudeCodeStartsInTheFolderOfTheDocuments() throws Exception {
    Path question = folder.resolve("question");
    Files.createDirectories(question.resolve("documents"));
    DocumentAccess access = access(question);

    assertEquals(
        question.resolve("documents").toRealPath().toString(),
        withScript("cat > /dev/null; " + RESULT + "\"$(pwd -P)\"", Duration.ofSeconds(10)).ask("Made-up", access));
  }

  private static DocumentAccess access(Path question) {
    return new DocumentAccess(
        "made-up-token",
        new DocumentAccess.Question(1L, Set.of(1L), new TaxYear(2022)),
        question,
        "http://127.0.0.1:1/mcp");
  }

  @Test
  void theCommandHoldsTheEffortLevelOfTheSetting() throws IOException {
    List<String> command = withScript("true", Duration.ofSeconds(1), "high").command(folder, null);

    assertEquals("high", command.get(command.indexOf("--effort") + 1));
    assertEquals(ClaudeCodeAssistant.MODEL, command.get(command.indexOf("--model") + 1));
  }

  @Test
  void withoutASettingTheEffortLevelIsMedium() throws IOException {
    StandardEnvironment environment = new StandardEnvironment();
    environment
        .getPropertySources()
        .remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
    environment
        .getPropertySources()
        .addLast(new ResourcePropertySource("classpath:application.properties"));

    String effort = environment.getProperty("makemytaxes.assistant.effort");
    List<String> command = withScript("true", Duration.ofSeconds(1), effort).command(folder, null);

    assertEquals("medium", command.get(command.indexOf("--effort") + 1));
  }

  @Test
  void aWrongEffortLevelStopsTheStartAndNamesTheAllowedLevels() {
    IllegalArgumentException error =
        assertThrows(
            IllegalArgumentException.class,
            () -> new ClaudeCodeAssistant(folder.resolve("claude").toString(), folder, "fast"));

    assertEquals(
        "makemytaxes.assistant.effort must be one of low, medium, high, xhigh, max, not \"fast\".",
        error.getMessage());
  }

  private ClaudeCodeAssistant withScript(String body, Duration timeout) throws IOException {
    return withScript(body, timeout, "medium");
  }

  private ClaudeCodeAssistant withScript(String body, Duration timeout, String effort)
      throws IOException {
    Path script = folder.resolve("claude");
    Files.writeString(script, "#!/bin/sh\n" + body + "\n");
    assertTrue(script.toFile().setExecutable(true));
    return new ClaudeCodeAssistant(
        new ClaudeCodeAssistant.Settings(script.toString(), folder.resolve("config"), timeout, effort),
        Map.of(ClaudeCodeAssistant.TOKEN_VARIABLE, "made-up-token", "PATH", "/usr/bin:/bin"),
        ProcessBuilder::start);
  }
}
