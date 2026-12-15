//
//  ShareCodeTests.swift
//  TrackerheartTests
//

import Testing
@testable import Trackerheart

struct ShareCodeTests {
    // MARK: Generation

    @Test func generatedCodesAreSixCharactersFromTheAlphabet() throws {
        for _ in 0..<1_000 {
            let code = try ShareCode.generate()
            #expect(code.count == 6)
            #expect(code.allSatisfy { "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ".contains($0) })
        }
    }

    @Test func bytesMapToTheAlphabetModulo36() {
        let code = ShareCode.generate { _ in [0, 9, 10, 35, 36, 251, 0, 0, 0, 0, 0, 0] }
        #expect(code == "09AZ0Z")
    }

    @Test func bytesOf252OrMoreAreDiscarded() {
        let code = ShareCode.generate { _ in [252, 1, 253, 2, 254, 3, 255, 4, 5, 6, 7, 8] }
        #expect(code == "123456")
    }

    @Test func requestsMoreBytesUntilTheCodeIsComplete() {
        var batches: [[UInt8]] = [
            [255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 1, 2],
            [255, 3, 255, 4, 5, 6, 7, 8, 9, 10, 11, 12],
        ]
        var requestedCounts: [Int] = []
        let code = ShareCode.generate { count in
            requestedCounts.append(count)
            return batches.removeFirst()
        }
        #expect(code == "123456")
        #expect(requestedCounts == [12, 12])
    }

    @Test func byteLimitIs252() {
        #expect(ShareCode.byteLimit == 252)
    }

    // MARK: Normalization

    @Test func normalizeUppercases() {
        #expect(ShareCode.normalize("abc123") == "ABC123")
    }

    @Test func normalizeStripsAllWhitespace() {
        #expect(ShareCode.normalize(" A B C 1 2 3 ") == "ABC123")
        #expect(ShareCode.normalize("\tab\nc1\r\n23\u{00A0}") == "ABC123")
    }

    @Test func normalizeAcceptsTheFormattedCode() {
        #expect(ShareCode.normalize(ShareCode.formatted("XY7Q2K")) == "XY7Q2K")
    }

    @Test(arguments: ["", "     ", "ABC12", "ABC1234", "ABC-12", "ABC_12", "ÄBC123", "ABC12!"])
    func normalizeRejectsInvalidCodes(input: String) {
        #expect(ShareCode.normalize(input) == nil)
    }

    // MARK: Display

    @Test func formattedPutsSpacesBetweenCharacters() {
        #expect(ShareCode.formatted("ABC123") == "A B C 1 2 3")
    }
}
