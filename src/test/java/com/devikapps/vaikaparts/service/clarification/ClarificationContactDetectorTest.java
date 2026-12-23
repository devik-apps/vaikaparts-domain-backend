package com.devikapps.vaikaparts.service.clarification;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ClarificationContactDetectorTest {

  private final ClarificationContactDetector detector = new ClarificationContactDetector();

  @Test
  void detectsLocalAndInternationalPhoneNumbersWithSeparators() {
    assertTrue(detector.containsContact("Appelez le 032 12 345 67"));
    assertTrue(detector.containsContact("WhatsApp +261 32-12-345-67"));
    assertTrue(detector.containsContact("00 261 32 12 345 67"));
    assertTrue(detector.containsContact("032---12...345///67"));
    assertTrue(detector.containsContact("+261\t\t32 12\t345 67"));
    assertTrue(detector.containsContact("０３２　　１２　３４５　６７"));
  }

  @Test
  void detectsEmailUrlAndHandleEvenWhenSeparatedBySpaces() {
    assertTrue(detector.containsContact("me @ example . com"));
    assertTrue(detector.containsContact("h t t p s : / / example . com/catalogue"));
    assertTrue(detector.containsContact("contact @ vendeur"));
  }

  @Test
  void permitsAlphanumericPartReferencesAndDoesNotChangeText() {
    var reference = "Référence pièce ABC-12345678, à vérifier";
    assertFalse(detector.containsContact(reference));
    assertTrue(detector.containsContact("+261 32 12 345 67"));
    assertTrue(detector.normalize("A  B").equals("ab"));
  }
}
