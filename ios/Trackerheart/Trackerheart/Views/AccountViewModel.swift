//
//  AccountViewModel.swift
//  Trackerheart
//

import Observation

/// Linking the other provider and deleting the account, for the Account
/// screen. Ported from web/src/pages/account.tsx. Signing out goes through
/// `AuthModel`, as everywhere else.
@Observable
final class AccountViewModel {
    enum Activity {
        case linking
        case deleting
    }

    /// What's in progress, so the buttons can't start another.
    private(set) var activity: Activity?
    var statusMessage: StatusMessage?

    private let service: any AuthService
    private let repository: any Repository

    init(service: any AuthService = AppAuth.shared, repository: any Repository = AppRepository.shared) {
        self.service = service
        self.repository = repository
    }

    /// "Signed in with Apple and Google as rowan@example.com", naming the
    /// linked providers Apple first. `nil` while signed out.
    static func signedInText(for state: AuthState) -> String? {
        guard case .signedIn(_, let providers, let email) = state else { return nil }
        let names = providers.map(\.label)
        let via = names.isEmpty ? "" : " with \(names.joined(separator: " and "))"
        return "Signed in\(via)\(email.map { " as \($0)" } ?? "")"
    }

    /// The provider to offer linking: the one not yet linked, or `nil` once
    /// both are, or while signed out.
    static func unlinkedProvider(in state: AuthState) -> SignInProvider? {
        let providers = state.providers
        guard !providers.isEmpty else { return nil }
        return SignInProvider.allCases.first { !providers.contains($0) }
    }

    /// "Link Apple to Google account": the provider to link, then the one
    /// already linked.
    static func linkLabel(for provider: SignInProvider) -> String {
        "Link \(provider.label) to \(provider.other.label) account"
    }

    /// Shows the provider's sheet and links it, then shows "<provider>
    /// linked." Closing the sheet shows nothing.
    func link(_ provider: SignInProvider) async {
        guard activity == nil else { return }
        activity = .linking
        defer { activity = nil }
        statusMessage = nil
        do {
            try await service.link(provider)
            statusMessage = .success("\(provider.label) linked.")
        } catch {
            // A cancel has no description, so it shows nothing.
            statusMessage = AuthError(linking: provider, error: error).errorDescription.map(StatusMessage.error)
        }
    }

    /// Signs in again, deletes the user's Games and Characters, revokes the
    /// Apple token if Apple is linked and deletes the Firebase user, then
    /// clears the device's cache. `ContentView` returns Home once signed out.
    ///
    /// If any step fails, shows the error; trying again redoes every step.
    /// Closing the sheet stops the delete and shows nothing.
    func deleteAccount() async {
        guard activity == nil else { return }
        activity = .deleting
        statusMessage = nil
        do {
            try await service.deleteAccount { [repository] in
                try await repository.deleteAccountData()
            }
            await repository.clearLocalCache()
            // Stays "Deleting..." until the screen goes Home.
        } catch AuthError.cancelled {
            activity = nil
        } catch {
            activity = nil
            statusMessage = .error("Error deleting, please try again.")
        }
    }
}
