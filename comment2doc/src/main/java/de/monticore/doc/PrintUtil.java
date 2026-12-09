package de.monticore.doc;

import de.monticore.ast.ASTNode;
import de.monticore.ast.Comment;
import de.monticore.guidsl.GUIDSLMill;
import de.se_rwth.commons.Names;

import java.nio.file.Path;
import java.util.List;

public class PrintUtil {

  public String print(ASTNode node) {
    return GUIDSLMill.prettyPrint(node, false);
  }

  public String printComment(List<Comment> commentList) {
    StringBuilder comment = new StringBuilder();
    for (Comment c : commentList) {
      String formatted = c.getText()
              .replace("/**", "").replace("*/", "")
              .replaceAll("\\s*\\n\\s*", " ");
      comment.append(formatted);
    }
    return comment.toString();
  }

  /**
   * Prints a component description as Markdown: unlike {@link #printComment(List)}, the
   * line breaks are kept (without the common indentation), so that paragraphs and lists
   * of the comment survive.
   */
  public String printDescription(List<Comment> commentList) {
    StringBuilder description = new StringBuilder();
    for (Comment c : commentList) {
      if (!c.getText().startsWith("/**")) {
        continue;
      }
      if (description.length() > 0) {
        description.append("\n\n");
      }
      description.append(docCommentToMarkdown(c.getText()));
    }
    return description.toString();
  }

  /** The text of a doc comment ({@code /** ... *}{@code /}) without the markers and the common indentation. */
  public static String docCommentToMarkdown(String docComment) {
    String[] lines = docComment.substring(3, docComment.length() - 2).split("\r?\n", -1);
    int indent = Integer.MAX_VALUE;
    for (int i = 1; i < lines.length; i++) {
      if (!lines[i].isBlank()) {
        indent = Math.min(indent, lines[i].length() - lines[i].stripLeading().length());
      }
    }
    StringBuilder text = new StringBuilder(lines[0].strip());
    for (int i = 1; i < lines.length; i++) {
      text.append('\n').append(lines[i].isBlank() ? "" : lines[i].substring(indent).stripTrailing());
    }
    return text.toString().strip();
  }

  /** The first paragraph of a component description, e.g. for an overview. */
  public String printSummary(List<Comment> commentList) {
    return printDescription(commentList).split("\\n\\s*\\n")[0].replaceAll("\\s*\\n\\s*", " ");
  }

  public String printPath(String qName) {
    return Names.getPathFromPackage(qName).replace("\\", "/");
  }

  public String printRelativePath(Path from, Path to) {
    return "./" + from.getParent().relativize(to).toString().replace("\\", "/");
  }

}
