//
//  AccountView.swift
//  Trackerheart
//

import SwiftUI

/// The Account screen: how the user is signed in, a button to link the
/// provider not yet linked, Sign Out, Delete Account and the Privacy Policy
/// link. Ported from web/src/pages/account.tsx. It needs a signed-in user:
/// `ContentView` returns Home once the user signs out or deletes the account.
struct AccountView: View {
    @State private var model: AccountViewModel

    @Environment(AuthModel.self) private var auth

    init(model: AccountViewModel = AccountViewModel()) {
        _model = State(initialValue: model)
    }

    var body: some View {
        ScreenContainer(subtitle: "Account") {
            if let signedInText = AccountViewModel.signedInText(for: auth.state) {
                VStack(spacing: 16) {
                    Text(signedInText)
                        .multilineTextAlignment(.center)

                    if let provider = AccountViewModel.unlinkedProvider(in: auth.state) {
                        Button(AccountViewModel.linkLabel(for: provider)) {
                            Task { await model.link(provider) }
                        }
                        .buttonStyle(.tertiary.size(.full))
                        .disabled(model.activity != nil)
                    }

                    Button("Sign Out") {
                        Task {
                            // Already logged by the service, and the user
                            // stays here signed in to try again.
                            try? await auth.signOut()
                        }
                    }
                    .buttonStyle(.tertiary.size(.full))
                    .disabled(model.activity == .deleting)

                    ConfirmButton(
                        model.activity == .deleting ? "Deleting..." : "Delete Account",
                        message: "Delete your account and all your Games and Characters? This cannot be undone.",
                        style: .destructive.size(.full)
                    ) {
                        Task { await model.deleteAccount() }
                    }
                    .disabled(model.activity != nil)

                    PrivacyPolicyLink()
                }
                .frame(maxWidth: .infinity)
            }
        }
        .statusMessage($model.statusMessage)
    }
}

#Preview("Google") {
    let service = InMemoryAuthService(
        state: .signedIn(uid: "uid", providers: [.google], email: "rowan@example.com")
    )
    NavigationStack {
        AccountView(model: AccountViewModel(service: service, repository: InMemoryRepository()))
    }
    .environment(AuthModel(service: service, repository: InMemoryRepository()))
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}

#Preview("Both linked") {
    let service = InMemoryAuthService(
        state: .signedIn(uid: "uid", providers: [.apple, .google], email: "rowan@example.com")
    )
    NavigationStack {
        AccountView(model: AccountViewModel(service: service, repository: InMemoryRepository()))
    }
    .environment(AuthModel(service: service, repository: InMemoryRepository()))
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}
