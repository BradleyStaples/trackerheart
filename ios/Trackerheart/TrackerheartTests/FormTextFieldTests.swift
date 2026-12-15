//
//  FormTextFieldTests.swift
//  TrackerheartTests
//

import Testing
@testable import Trackerheart

struct FormTextFieldTests {
    @Test func keepsTextWithinTheLimit() {
        let longest = String(repeating: "a", count: 100)
        #expect(FormTextField.limitLength("The Sablewood", to: 100) == "The Sablewood")
        #expect(FormTextField.limitLength(longest, to: 100) == longest)
    }

    @Test func cutsLongTextToTheLimit() {
        #expect(FormTextField.limitLength("abcdef", to: 3) == "abc")
    }

    /// The Firestore rules count UTF-16 units, so 100 emoji are too long.
    @Test func countsUTF16Units() {
        let emoji = String(repeating: "😀", count: 100)
        #expect(FormTextField.limitLength(emoji, to: 100) == String(repeating: "😀", count: 50))
    }

    @Test func doesNotSplitACharacter() {
        #expect(FormTextField.limitLength("ab😀c", to: 3) == "ab")
        #expect(FormTextField.limitLength("ab😀c", to: 4) == "ab😀")
        // A family emoji is one character of 11 units.
        #expect(FormTextField.limitLength("a👨‍👩‍👧‍👦b", to: 11) == "a")
        #expect(FormTextField.limitLength("a👨‍👩‍👧‍👦b", to: 12) == "a👨‍👩‍👧‍👦")
    }
}
