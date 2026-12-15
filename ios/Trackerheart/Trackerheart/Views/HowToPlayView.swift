//
//  HowToPlayView.swift
//  Trackerheart
//

import SwiftUI

/// The How To Play screen: a walkthrough of the app for a GM and a player,
/// with a screenshot of each step. Ported from web/src/pages/how-to-play.tsx.
///
/// The screenshots follow one example: the GM Rowan runs a Game called
/// Sablewood, and the player Jules joins it with a Character called Marlowe
/// Fablewind.
struct HowToPlayView: View {
    var body: some View {
        ScreenContainer(subtitle: "How To Play", footerScreen: .howToPlay) {
            VStack(alignment: .leading, spacing: 16) {
                Text(Self.introduction)
                    // Links open in Safari through the default `openURL`
                    // action.
                    .tint(Theme.Colors.tealLight)

                SectionHeading("Getting started")

                StepHeading("1. Sign in")
                Text("On the Home screen, choose **Sign in with Apple** or **Sign in with Google**. There’s no separate sign-up: your first sign-in creates your Trackerheart account. Your Games and Characters belong to that account, so they appear wherever you sign in with it, on the web, iPhone or Android.")
                Screenshot(
                    .howToPlaySignIn,
                    description: "The Home screen while signed out, saying Sign in to track your Games and Characters, with the Sign in with Apple and Sign in with Google buttons and a Privacy Policy link."
                )

                StepHeading("2. Find your way around")
                Text("Once you’re signed in, the Home screen lists the Games you run as GM and the Characters you play. You can be a GM, a player, or both. The walkthrough below does both in one account: the GM Rowan runs a Game called Sablewood, and the player Jules joins it with a Character called Marlowe Fablewind.")
                Screenshot(
                    .howToPlayHomeEmpty,
                    description: "The Home screen, with no Games and no Characters yet, and the Add New Game and Add New Character buttons."
                )

                Divider()
                SectionHeading("For the GM")

                StepHeading("1. Create a Game")
                Text("On the Home screen, choose **Add New Game**. Enter a name for the Game and your name as GM, then choose **Save**.")
                Screenshot(
                    .howToPlayNewGame,
                    description: "The New Game form, with the Game name Sablewood, the GM name Rowan, Fear at 0 and a Save button."
                )

                StepHeading("2. Share the Invite Code")
                Text("Once it’s saved, the Game shows its 6-character **Invite Code**. Choose **Copy** and send the code to your players, or read it out at the table.")
                Screenshot(
                    .howToPlayGame,
                    description: "The Sablewood Game screen, showing the Invite Code \(Self.spacedInviteCode) with a Copy button, Fear at 0, and the Delete and Save buttons."
                )

                StepHeading("3. Set Fear and watch the table")
                Text("A new Game starts at 0 Fear by default in Trackerheart. But in Daggerheart, the GM starts with Fear equal to the number of players, so set it once everyone has joined: tap a skull to set Fear to that number, or the slashed circle to set it to 0, then choose **Save**.")
                Text("Every Character that joins appears under **Characters in game**, with its resources, which the players control. They update as soon as the player saves, so you never need to refresh. **Remove from Game** takes a Character out of your Game.")
                Screenshot(
                    .howToPlayGameWithCharacter,
                    description: "The Sablewood Game screen, scrolled down to Characters in game, which lists Marlowe Fablewind, played by Jules, with 2 Hope, 1 Hit Point, 2 Stress and 1 Armor Slot marked, and a Remove from Game button."
                )

                Divider()
                SectionHeading("For players")

                StepHeading("1. Create a Character")
                Text("On the Home screen, choose **Add New Character**. Enter your Character’s name and your own name.")
                Text("From your character sheet, pick the **Max** for Hit Points, Stress and Armor Slots; icons past the Max are grayed out. Then tap the icons to mark your current Hope, Hit Points, Stress and Armor Slots. Tapping an icon sets the value to that number, and the slashed circle sets it to 0. Choose **Save** when you’re done.")
                Screenshot(
                    .howToPlayNewCharacter,
                    description: "The New Character form for Marlowe Fablewind, played by Jules, scrolled down to show 2 Hope, Hit Points 1 of 6, Stress 2 of 6, Armor Slots 1 of 3, and a Save button."
                )

                StepHeading("2. Join the Game")
                Text("Below your saved Character, enter the Invite Code from your GM under **Join a Game** and choose **Join Game**. Capital letters and spaces don’t matter.")
                Screenshot(
                    .howToPlayJoinGame,
                    description: "The Marlowe Fablewind Character screen, with the Invite Code \(Self.inviteCode) entered in the Join a Game form above the Join Game button, and the keyboard still open."
                )

                StepHeading("3. Play")
                Text("Once you’ve joined, your Character shows the Game it’s part of and the GM’s Fear, which updates in real time by the GM. As you gain Hope or take damage, tap the icons, then choose **Save** so your GM sees the changes. **Leave Game** takes your Character out of the Game.")
                Screenshot(
                    .howToPlayCharacterInGame,
                    description: "The Marlowe Fablewind Character screen after saving, scrolled down to show that the character is part of Sablewood by Rowan, the GM’s Fear at 2, and a Leave Game button."
                )

                Divider()
                SectionHeading("Good to know")
                VStack(alignment: .leading, spacing: 8) {
                    BulletItem("Nothing changes for anyone else until you choose **Save**. On a saved Game or Character, Save stays grayed out until you’ve changed something.")
                    BulletItem("If you leave a screen with unsaved changes, Trackerheart asks before discarding them.")
                    BulletItem("A Character can be in one Game at a time. To move it to another Game, leave the first one, then join the next.")
                    BulletItem("**Delete** removes a Game or Character for good. Deleting a Game also removes every Character from it.")
                    BulletItem("The **Account** link at the bottom of the Home screen shows how you’re signed in. From there you can link your other sign-in (Apple or Google) so either one opens the same account, **Sign Out**, or **Delete Account**, which deletes your account and all your Games and Characters.")
                    BulletItem("If Trackerheart says your email is already used with the other sign-in, sign in that way instead, then link this one from your Account.")
                }
                Text("Your Games and Characters are listed on the Home screen. Choose one to open it again.")
                Screenshot(
                    .howToPlayHome,
                    description: "The Home screen listing the Game Sablewood and the Character Marlowe Fablewind."
                )
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }

    /// The Invite Code shown in the screenshots.
    private static let inviteCode = "RRNKH4"

    /// The Invite Code as the Game screen shows it, with spaces between the
    /// characters.
    private static let spacedInviteCode = inviteCode.map(String.init).joined(separator: " ")

    /// The opening paragraph, with Daggerheart linking to its website and the
    /// resources in bold.
    private static let introduction: AttributedString = {
        var daggerheart = AttributedString("Daggerheart")
        daggerheart.link = URL(string: "https://www.daggerheart.com")
        daggerheart.underlineStyle = .single

        var text = AttributedString("Trackerheart keeps track of the resources in a game of ")
        text += daggerheart
        // Markdown for the bold resource names.
        text += (try? AttributedString(markdown: ", so everyone at the table can see them. The Game Master (GM) runs a Game and tracks its **Fear**. Each player brings a Character and tracks its **Hope**, **Hit Points**, **Stress** and **Armor Slots**."))
            ?? AttributedString(", so everyone at the table can see them.")
        return text
    }()
}

/// A section heading, such as "For the GM".
private struct SectionHeading: View {
    private let title: String

    init(_ title: String) {
        self.title = title
    }

    var body: some View {
        Text(title)
            .font(Theme.Fonts.sectionHeading)
            .foregroundStyle(Theme.Colors.goldLight)
            .padding(.top, 8)
            .accessibilityAddTraits(.isHeader)
    }
}

/// A numbered step under For the GM or For players.
private struct StepHeading: View {
    private let title: String

    init(_ title: String) {
        self.title = title
    }

    var body: some View {
        Text(title)
            .font(Theme.Fonts.stepHeading)
            .foregroundStyle(Theme.Colors.goldLight)
            .accessibilityAddTraits(.isHeader)
    }
}

/// A screenshot of the app, framed like the web page's, with a description
/// for VoiceOver.
private struct Screenshot: View {
    private let image: ImageResource
    private let description: String

    init(_ image: ImageResource, description: String) {
        self.image = image
        self.description = description
    }

    var body: some View {
        Image(image)
            .resizable()
            .scaledToFit()
            .clipShape(.rect(cornerRadius: 8))
            .overlay {
                RoundedRectangle(cornerRadius: 8)
                    .stroke(Theme.Colors.gray, lineWidth: 2)
            }
            .shadow(color: .black.opacity(0.4), radius: 16, y: 8)
            .frame(maxWidth: .infinity)
            .padding(.bottom, 8)
            .accessibilityLabel(description)
    }
}

/// A teal rule between the sections.
private struct Divider: View {
    var body: some View {
        Rectangle()
            .fill(Theme.Colors.teal)
            .frame(height: 2)
            .padding(.vertical, 8)
            .accessibilityHidden(true)
    }
}

/// An item in the Good to know list.
private struct BulletItem: View {
    private let text: LocalizedStringKey

    init(_ text: LocalizedStringKey) {
        self.text = text
    }

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 8) {
            Text("•")
                .accessibilityHidden(true)
            Text(text)
        }
    }
}

#Preview {
    NavigationStack {
        HowToPlayView()
    }
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}
