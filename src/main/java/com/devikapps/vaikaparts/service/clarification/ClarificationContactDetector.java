package com.devikapps.vaikaparts.service.clarification;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Detects contact details in clarification text without changing the text stored by the API. */
@Component
public class ClarificationContactDetector {

  private static final Pattern EMAIL =
      Pattern.compile(
          "(?<![a-z0-9])[a-z0-9._%+\\-]+@[a-z0-9\\-]+(?:\\.[a-z0-9\\-]+)+",
          Pattern.CASE_INSENSITIVE);
  private static final Pattern URL =
      Pattern.compile(
          "(?:https?://|www\\.)[a-z0-9.-]+(?:\\.[a-z]{2,})(?:/[^\\s]*)?"
              + "|(?<![@a-z0-9])(?:[a-z0-9-]+\\.)+(?:com|net|org|mg|fr|io|co|app|dev)(?![a-z])",
          Pattern.CASE_INSENSITIVE);
  private static final Pattern HANDLE = Pattern.compile("@[a-z0-9_]{2,}", Pattern.CASE_INSENSITIVE);
  private static final Pattern PHONE =
      Pattern.compile(
          "(?<![a-z0-9])(?:\\+|00)?(?:[0-9][\\s\\p{Z}().\\-/]*){7,14}[0-9](?![a-z0-9])",
          Pattern.CASE_INSENSITIVE);

  public boolean containsContact(String text) {
    if (text == null || text.isBlank()) return false;

    var normalized = normalize(text);
    if (EMAIL.matcher(normalized).find()
        || URL.matcher(normalized).find()
        || HANDLE.matcher(normalized).find()) {
      return true;
    }

    // Separators are ignored only for phone detection. Letters remain in the string so an
    // alphanumeric part reference such as "ABC-12345678" is not mistaken for a phone number.
    var phoneText = normalizeKeepingSeparators(text);
    var phoneMatcher = PHONE.matcher(phoneText);
    while (phoneMatcher.find()) {
      if (!isPartReference(phoneText, phoneMatcher)) return true;
    }
    return false;
  }

  public boolean detectsContact(String text) {
    return containsContact(text);
  }

  public String normalize(String text) {
    return normalizeKeepingSeparators(text).replaceAll("\\s+", "");
  }

  private String normalizeKeepingSeparators(String text) {
    return Normalizer.normalize(text, Normalizer.Form.NFKC)
        .toLowerCase(Locale.ROOT)
        .replaceAll("[\\u200B\\u200C\\u200D\\uFEFF]", "");
  }

  private boolean isPartReference(String text, Matcher matcher) {
    var start = matcher.start();
    var end = matcher.end();
    return (start > 0
            && isReferenceSeparator(text.charAt(start - 1))
            && start > 1
            && Character.isLetterOrDigit(text.charAt(start - 2)))
        || (end < text.length()
            && isReferenceSeparator(text.charAt(end))
            && end + 1 < text.length()
            && Character.isLetterOrDigit(text.charAt(end + 1)));
  }

  private boolean isReferenceSeparator(char value) {
    return value == '-' || value == '_' || value == '/' || value == '.';
  }
}
