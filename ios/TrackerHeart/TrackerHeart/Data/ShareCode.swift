//
//  ShareCode.swift
//  TrackerHeart
//

import Foundation
import Security

/// Generating, normalizing and displaying Game share codes (the "Invite Code"
/// in the UI). See "Share codes" in docs/data-model.md.
nonisolated enum ShareCode {
    static let alphabet = Array("0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ")
    static let length = 6

    /// Random bytes at or above this are discarded. 256 isn't a multiple of 36,
    /// so keeping them would favor the first few characters.
    static let byteLimit = 256 - (256 % alphabet.count)

    struct RandomBytesError: Error, Sendable {
        let status: OSStatus
    }

    /// Returns a new code with each character drawn uniformly from 0-9 and A-Z,
    /// using a cryptographically secure random source.
    static func generate() throws -> String {
        try generate(randomBytes: secureRandomBytes)
    }

    /// Builds a code from the given random source, which returns the requested
    /// number of bytes. Tests use this to supply known bytes.
    static func generate(randomBytes: (Int) throws -> [UInt8]) rethrows -> String {
        var code = ""
        while code.count < length {
            for byte in try randomBytes(length * 2) {
                if Int(byte) < byteLimit && code.count < length {
                    code.append(alphabet[Int(byte) % alphabet.count])
                }
            }
        }
        return code
    }

    /// Strips all whitespace and uppercases the code a player entered. Returns
    /// nil if the result isn't a valid share code, so callers can report
    /// "no such Game" without querying.
    static func normalize(_ input: String) -> String? {
        let code = input.filter { !$0.isWhitespace }.uppercased()
        guard isValid(code) else { return nil }
        return code
    }

    /// Whether the code matches `^[0-9A-Z]{6}$`.
    static func isValid(_ code: String) -> Bool {
        code.count == length && code.allSatisfy { alphabet.contains($0) }
    }

    /// The code with spaces between its characters, as shown to players
    /// (`A B C 1 2 3`).
    static func formatted(_ code: String) -> String {
        code.map(String.init).joined(separator: " ")
    }

    private static func secureRandomBytes(count: Int) throws -> [UInt8] {
        var bytes = [UInt8](repeating: 0, count: count)
        let status = SecRandomCopyBytes(kSecRandomDefault, count, &bytes)
        guard status == errSecSuccess else {
            throw RandomBytesError(status: status)
        }
        return bytes
    }
}
