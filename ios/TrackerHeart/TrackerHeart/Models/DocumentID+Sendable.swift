//
//  DocumentID+Sendable.swift
//  TrackerHeart
//

import FirebaseFirestore

// FirebaseFirestore marks `ServerTimestamp` Sendable but not `DocumentID`, so
// models using it couldn't cross actors. It only stores an optional `Value`,
// so it's safe whenever `Value` is.
extension DocumentID: @retroactive @unchecked Sendable where Value: Sendable {}
