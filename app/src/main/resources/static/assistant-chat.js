// The chat column shows the newest message at the bottom: after the page loads and after htmx
// swaps in a new question or answer, the messages scroll to the end.
//
// A question and the walkthrough show the answer while the assistant writes it: the script asks
// the stream of the same address and shows each part and each source that the assistant reads.
// When the answer is complete, it loads the stored conversation. Without this script, htmx sends
// the request as before and the answer shows when it is complete.
(function () {
  var FAILED = "Der Assistent hat nicht geantwortet.";

  function scrollToNewest() {
    var messages = document.querySelector("#assistant-chat .assistant-scroll");
    if (messages) {
      messages.scrollTop = messages.scrollHeight;
    }
  }

  scrollToNewest();
  document.body.addEventListener("htmx:afterSettle", function (event) {
    var target = event.detail.target;
    if (target && target.id === "assistant-conversation") {
      scrollToNewest();
    }
  });

  document.body.addEventListener("htmx:confirm", function (event) {
    var elt = event.detail.elt;
    var conversation = document.getElementById("assistant-conversation");
    if (!conversation || !conversation.contains(elt) || !window.fetch || !window.ReadableStream) {
      return;
    }
    var form = elt.matches("form.assistant-ask") ? elt : null;
    if (!form && !elt.matches("button.assistant-walkthrough")) {
      return;
    }
    event.preventDefault();
    stream(conversation, elt, form);
  });

  function stream(conversation, elt, form) {
    var view = startView(conversation, form);
    var body = form ? new URLSearchParams(new FormData(form)) : new URLSearchParams();
    var outcome = { error: FAILED };
    fetch(elt.getAttribute("hx-post") + "/stream", { method: "POST", body: body })
      .then(function (response) {
        if (!response.ok || !response.body) {
          throw new Error("no stream");
        }
        return readLines(response.body.getReader(), function (line) {
          if (line.text !== undefined) {
            view.write(line.text);
          } else if (line.reading !== undefined) {
            view.reading(line.reading);
          } else if (line.done) {
            outcome = { done: true };
          } else if (line.error !== undefined) {
            outcome = { error: line.error };
          }
        });
      })
      .catch(function () {
        outcome = { error: FAILED };
      })
      .then(function () {
        if (outcome.done) {
          htmx.ajax("GET", conversation.getAttribute("data-conversation"), {
            target: "#assistant-conversation",
            swap: "outerHTML",
          });
        } else {
          view.fail(outcome.error);
        }
      });
  }

  // Reads the stream line by line. Each line is one JSON object.
  function readLines(reader, onLine) {
    var decoder = new TextDecoder();
    var buffer = "";
    function handle(text) {
      if (text.trim() !== "") {
        onLine(JSON.parse(text));
      }
    }
    function pump() {
      return reader.read().then(function (chunk) {
        if (chunk.done) {
          handle(buffer + decoder.decode());
          return;
        }
        buffer += decoder.decode(chunk.value, { stream: true });
        var lines = buffer.split("\n");
        buffer = lines.pop();
        lines.forEach(handle);
        return pump();
      });
    }
    return pump();
  }

  // The panel while the assistant works: the question, the answer so far, the source that the
  // assistant reads, and the buttons waiting. Text goes in as text, never as HTML.
  function startView(conversation, form) {
    var messages = conversation.querySelector(".assistant-messages");
    var working = conversation.querySelector("#assistant-working");
    var status = conversation.querySelector(".assistant-reading");
    var buttons = conversation.querySelectorAll("button");
    var added = [];
    var oldError = conversation.querySelector(".assistant-error");
    if (oldError) {
      oldError.remove();
    }
    if (form) {
      added.push(message(messages, "from-user", form.querySelector("textarea").value.trim()));
    }
    var answer = message(messages, "assistant-writing", "");
    added.push(answer);
    buttons.forEach(function (button) {
      button.disabled = true;
    });
    working.classList.add("htmx-request");
    scrollToNewest();
    return {
      write: function (part) {
        answer.textContent += part;
        scrollToNewest();
      },
      // The answer that the app stores is the text after the last tool call, so the text before
      // a tool call goes away and the panel shows the same answer that it shows after a reload.
      reading: function (source) {
        answer.textContent = "";
        status.textContent = source;
      },
      fail: function (error) {
        added.forEach(function (item) {
          item.remove();
        });
        var shown = document.createElement("p");
        shown.className = "assistant-error";
        shown.textContent = error;
        conversation.querySelector(".assistant-scroll").appendChild(shown);
        status.textContent = "";
        working.classList.remove("htmx-request");
        buttons.forEach(function (button) {
          button.disabled = false;
        });
        scrollToNewest();
      },
    };
  }

  function message(messages, className, text) {
    var item = document.createElement("li");
    item.className = className;
    item.textContent = text;
    messages.appendChild(item);
    return item;
  }
})();
