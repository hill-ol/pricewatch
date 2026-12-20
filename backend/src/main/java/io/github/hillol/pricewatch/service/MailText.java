package io.github.hillol.pricewatch.service;

import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Turns a MIME email into what PriceWatch needs:
 * - Text
 * - For confirmation emails: the link
 */
final class MailText {

  private static final Pattern DROP_BLOCKS =
      Pattern.compile("(?is)<(style|script|head)\\b.*?</\\1>");
  private static final Pattern LINE_BREAKS =
      Pattern.compile("(?i)<br\\s*/?>|</(p|div|tr|li|h[1-6]|td)>");
  private static final Pattern TAGS = Pattern.compile("<[^>]+>");
  private static final Pattern ENTITY = Pattern.compile("(?i)&(#x[0-9a-f]+|#[0-9]+|[a-z]+);");
  /** Invisible characters marketing emails pad text with; they would split a code from its label. */
  private static final Pattern INVISIBLE = Pattern.compile("[\\u00AD\\u034F\\u200B-\\u200D\\u2060\\uFEFF]");
  private static final Pattern LINKS =
      Pattern.compile("(?is)<a\\b[^>]*\\bhref\\s*=\\s*[\"'](https://[^\"']+)[\"'][^>]*>(.*?)</a>");
  private static final Pattern CONFIRM_WORDS =
      Pattern.compile("(?i)confirm|verify|opt-?in|subscri");
  /** Footers say "unsubscribe" and "manage your subscription"; those links must never be offered. */
  private static final Pattern NOT_CONFIRM =
      Pattern.compile("(?i)unsubscri|manage|preferences|opt-?out");
  /** Asks you to confirm ("confirm your email"), unlike a promo footer ("you confirmed your subscription"). */
  private static final Pattern CONFIRMATION_EMAIL = Pattern.compile(
      "(?i)\\b(confirm|verify)\\s+(your\\s+|the\\s+|this\\s+)?(subscription|email|e-mail|sign.?up|opt-?in)");

  private MailText() {
  }

  /** Text from every part, so a code that only the HTML version shows is still found. */
  static String text(Part part) throws MessagingException, IOException {
    if (part.isMimeType("text/plain")) {
      return content(part);
    }
    if (part.isMimeType("text/html")) {
      return htmlToText(content(part));
    }
    if (part.isMimeType("multipart/*") && part.getContent() instanceof Multipart multipart) {
      StringBuilder text = new StringBuilder();
      for (int i = 0; i < multipart.getCount(); i++) {
        text.append(text(multipart.getBodyPart(i))).append('\n');
      }
      return text.toString();
    }
    return "";
  }

  static String html(Part part) throws MessagingException, IOException {
    if (part.isMimeType("text/html")) {
      return content(part);
    }
    if (part.isMimeType("multipart/*") && part.getContent() instanceof Multipart multipart) {
      for (int i = 0; i < multipart.getCount(); i++) {
        String html = html(multipart.getBodyPart(i));
        if (!html.isEmpty()) {
          return html;
        }
      }
    }
    return "";
  }

  static String confirmLink(String subject, String text, String html) {
    if (!CONFIRMATION_EMAIL.matcher(subject + "\n" + text).find()) {
      return null;
    }
    Matcher links = LINKS.matcher(html);
    while (links.find()) {
      String url = links.group(1);
      String label = TAGS.matcher(links.group(2)).replaceAll("");
      String both = label + " " + url;
      if (CONFIRM_WORDS.matcher(both).find() && !NOT_CONFIRM.matcher(both).find()) {
        return url.replace("&amp;", "&");
      }
    }
    return null;
  }

  static String htmlToText(String html) {
    String text = DROP_BLOCKS.matcher(html).replaceAll(" ");
    text = LINE_BREAKS.matcher(text).replaceAll("\n");
    text = TAGS.matcher(text).replaceAll(" ");
    text = ENTITY.matcher(text).replaceAll(entity -> Matcher.quoteReplacement(decode(entity.group(1))));
    text = INVISIBLE.matcher(text).replaceAll("");
    return text.replaceAll("\\h+", " ");
  }

  /** One entity, decoded in a single pass so "&amp;#39;" stays "&#39;". Unknown names are kept as written. */
  private static String decode(String entity) {
    String name = entity.toLowerCase(Locale.ROOT);
    if (name.startsWith("#")) {
      try {
        int codePoint = name.startsWith("#x")
            ? Integer.parseInt(name.substring(2), 16)
            : Integer.parseInt(name.substring(1));
        if (Character.isValidCodePoint(codePoint)) {
          return Character.toString(codePoint);
        }
      } catch (NumberFormatException e) {
        // Too long to be a real character; fall through and keep it as written.
      }
      return "&" + entity + ";";
    }
    return switch (name) {
      case "nbsp" -> " ";
      case "amp" -> "&";
      case "lt" -> "<";
      case "gt" -> ">";
      case "quot", "ldquo", "rdquo" -> "\"";
      case "apos", "lsquo", "rsquo" -> "'";
      case "zwnj", "zwj", "shy" -> "";
      default -> "&" + entity + ";";
    };
  }

  /** An unknown charset is read as UTF-8: codes are plain ASCII, so they survive either way. */
  private static String content(Part part) throws MessagingException, IOException {
    try {
      return part.getContent() instanceof String s ? s : "";
    } catch (UnsupportedEncodingException e) {
      try (InputStream in = part.getInputStream()) {
        return new String(in.readAllBytes(), StandardCharsets.UTF_8);
      }
    }
  }
}
