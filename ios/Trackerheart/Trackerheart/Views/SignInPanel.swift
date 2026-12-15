//
//  SignInPanel.swift
//  Trackerheart
//

import AuthenticationServices
import SwiftUI

/// Shown on Home in place of the lists while signed out: the signed-out
/// message, "Sign in with Apple" and "Sign in with Google", and the Privacy
/// Policy link. Ported from web/src/components/SignIn.tsx.
///
/// Both buttons are the same size, Apple first (see Sign-in in
/// docs/requirements.md). Each follows its provider's branding guidelines
/// rather than the app's button styles: Apple's own button in its white style,
/// for a dark background, and Google's light theme.
struct SignInPanel: View {
    /// Where failures are shown, through the screen's `statusMessage`.
    @Binding var message: StatusMessage?

    @Environment(AuthModel.self) private var auth

    /// Apple's minimum height is 30pt and Google's is 40pt; 44pt is the
    /// smallest comfortable tap target on iOS.
    private static let buttonHeight: CGFloat = 44
    /// The web's `rounded-md`.
    private static let cornerRadius: CGFloat = 6

    var body: some View {
        VStack(spacing: 16) {
            Text("Sign in to track your Games and Characters.")
                .multilineTextAlignment(.center)

            appleButton
                .overlay {
                    if auth.signsInWithoutAppleSheet {
                        // The in-memory auth service, for UI tests: Apple's
                        // button, unchanged so screenshots match, under a
                        // clear layer that takes its taps and signs in
                        // without Apple's sheet. Hidden from accessibility,
                        // so tests find Apple's button and tap the layer
                        // over it.
                        Color.clear
                            .contentShape(.rect)
                            .onTapGesture {
                                Task {
                                    message = await auth.signInWithAppleWithoutSheet()
                                }
                            }
                            .accessibilityHidden(true)
                    }
                }

            Button("Sign in with Google") {
                Task {
                    message = await auth.signInWithGoogle()
                }
            }
            .buttonStyle(GoogleSignInButtonStyle(height: Self.buttonHeight, cornerRadius: Self.cornerRadius))

            PrivacyPolicyLink()
        }
        .disabled(auth.isSigningIn)
        .frame(maxWidth: .infinity)
    }

    private var appleButton: some View {
        SignInWithAppleButton(.signIn) { request in
            auth.prepare(request)
        } onCompletion: { result in
            Task {
                message = await auth.signInWithApple(result)
            }
        }
        .signInWithAppleButtonStyle(.white)
        .frame(height: Self.buttonHeight)
        .clipShape(.rect(cornerRadius: Self.cornerRadius))
    }
}

/// Google's light theme: a white fill, a #747775 border, #1f1f1f Roboto
/// Medium text and the standard four-color G, unchanged, before it.
private struct GoogleSignInButtonStyle: ButtonStyle {
    let height: CGFloat
    let cornerRadius: CGFloat

    func makeBody(configuration: Configuration) -> some View {
        let shape = RoundedRectangle(cornerRadius: cornerRadius)
        HStack(spacing: 10) {
            Image(.googleLogo)
                .resizable()
                .frame(width: 20, height: 20)
                .accessibilityHidden(true)
            configuration.label
                .font(Theme.Fonts.googleButton)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
        }
        .foregroundStyle(Color(hex: 0x1f1f1f))
        .padding(.horizontal, 12)
        .frame(maxWidth: .infinity)
        .frame(height: height)
        // Google's pressed state: a 12% #303030 overlay on the fill.
        .background(.white, in: shape)
        .overlay {
            if configuration.isPressed {
                shape.fill(Color(hex: 0x303030).opacity(0.12))
            }
        }
        .overlay {
            shape.strokeBorder(Color(hex: 0x747775), lineWidth: 1)
        }
        .contentShape(shape)
        // The button's height is fixed to match Apple's, which doesn't grow
        // with Dynamic Type either.
        .dynamicTypeSize(...DynamicTypeSize.accessibility1)
    }
}

#Preview {
    @Previewable @State var message: StatusMessage?

    NavigationStack {
        ScreenContainer(subtitle: "An app to track GM & Player resources in Daggerheart") {
            SignInPanel(message: $message)
        }
        .statusMessage($message)
    }
    .environment(AuthModel(service: InMemoryAuthService(state: .signedOut), repository: InMemoryRepository()))
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}
