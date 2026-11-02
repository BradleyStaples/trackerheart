//
//  ModelEncodingTests.swift
//  TrackerheartTests
//

import Foundation
import Testing
import FirebaseFirestore
@testable import Trackerheart

/// The rules reject a create unless it has exactly the fields in
/// docs/data-model.md, with server timestamps and integers stored as integers.
struct ModelEncodingTests {
    @Test func newGameEncodesExactlyTheDataModelFields() throws {
        let input = GameInput(name: "The Witherwild", gameMasterName: "Sam", fear: 0)
        let game = Game(input: input, shareCode: "A1B2C3", ownerUid: "gm-uid")

        let fields = try Firestore.Encoder().encode(game)

        #expect(Set(fields.keys) == [
            "name", "gameMasterName", "fear", "shareCode", "ownerUid",
            "createdAt", "lastModifiedAt",
        ])
        #expect(fields["name"] as? String == "The Witherwild")
        #expect(fields["gameMasterName"] as? String == "Sam")
        #expect(isInteger(fields["fear"], equalTo: 0))
        #expect(fields["shareCode"] as? String == "A1B2C3")
        #expect(fields["ownerUid"] as? String == "gm-uid")
        #expect(isServerTimestamp(fields["createdAt"]))
        #expect(isServerTimestamp(fields["lastModifiedAt"]))
    }

    @Test func newCharacterEncodesExactlyTheDataModelFields() throws {
        let input = CharacterInput(
            name: "Marlowe",
            playerName: "Alex",
            hope: 2,
            stress: 1,
            maxStress: 6,
            hitPoints: 3,
            maxHitPoints: 7,
            armorSlots: 0,
            maxArmorSlots: 4
        )
        let character = Character(input: input, ownerUid: "player-uid")

        let fields = try Firestore.Encoder().encode(character)

        #expect(Set(fields.keys) == [
            "name", "playerName", "hope", "stress", "maxStress", "hitPoints",
            "maxHitPoints", "armorSlots", "maxArmorSlots", "ownerUid",
            "createdAt", "lastModifiedAt",
        ])
        #expect(fields["name"] as? String == "Marlowe")
        #expect(fields["playerName"] as? String == "Alex")
        #expect(isInteger(fields["hope"], equalTo: 2))
        #expect(isInteger(fields["stress"], equalTo: 1))
        #expect(isInteger(fields["maxStress"], equalTo: 6))
        #expect(isInteger(fields["hitPoints"], equalTo: 3))
        #expect(isInteger(fields["maxHitPoints"], equalTo: 7))
        #expect(isInteger(fields["armorSlots"], equalTo: 0))
        #expect(isInteger(fields["maxArmorSlots"], equalTo: 4))
        #expect(fields["ownerUid"] as? String == "player-uid")
        #expect(isServerTimestamp(fields["createdAt"]))
        #expect(isServerTimestamp(fields["lastModifiedAt"]))
    }

    /// Firestore stores a floating-point NSNumber as a double, which the rules'
    /// `is int` checks reject.
    private func isInteger(_ value: Any?, equalTo expected: Int) -> Bool {
        guard let number = value as? NSNumber else { return false }
        return !CFNumberIsFloatType(number) && number.intValue == expected
    }

    private func isServerTimestamp(_ value: Any?) -> Bool {
        (value as? FieldValue)?.isEqual(FieldValue.serverTimestamp()) ?? false
    }
}
