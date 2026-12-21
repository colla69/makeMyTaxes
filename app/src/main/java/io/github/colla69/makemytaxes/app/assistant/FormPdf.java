package io.github.colla69.makemytaxes.app.assistant;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

/** The text of an official form PDF, page by page, as PDFBox reads it. */
final class FormPdf {

  private FormPdf() {}

  /**
   * The text of each page, in the order of its place on the page, so that the line number in the
   * margin of a form stays at the start of its line.
   */
  static String text(Path pdf) {
    try (PDDocument document = Loader.loadPDF(pdf.toFile())) {
      PDFTextStripper stripper = new PDFTextStripper();
      stripper.setSortByPosition(true);
      StringBuilder text = new StringBuilder();
      for (int page = 1; page <= document.getNumberOfPages(); page++) {
        stripper.setStartPage(page);
        stripper.setEndPage(page);
        text.append("--- Seite ").append(page).append("\n").append(stripper.getText(document));
      }
      return text.toString();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
