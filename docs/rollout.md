# Sign-in rollout

The steps to release the sign-in work, done by hand once every task in
`docs/sign-in-tasks.md` is finished. Task numbers, setup steps (S1 to S6) and
decisions (D1 to D6) below refer to that doc.

There are no real users yet, so the rollout is a cutover rather than a phased
release: merge, lock the backend to Google and Apple users, wipe the test data,
check the web app, then do the store paperwork and the first iOS and Android
releases.

Plan on an afternoon for R1 to R4. R5 and R6 take longer: Apple and Google
review each app, usually within a few days, and a new personal Google Play
account must run a closed test for 14 days before it can publish (R6).

Console menus get renamed and moved from time to time. If a path below doesn't
match what you see, search the console for the page's name.

## Before you start

Do these first, since some of them take days:

1. **Google Play developer account.** If you don't have one, sign up at
   [play.google.com/console](https://play.google.com/console). It costs a
   one-time US$25, and Google verifies your identity, which can take a few days.
   Note whether it's a **personal** or an **organization** account: a personal
   account created after November 2023 must run a closed test with at least 12
   testers for 14 days in a row before it can publish to production (R6, Android
   step 9). Start lining up those testers now.
2. **Apple Developer Program.** You joined it for S2. Check in
   [App Store Connect](https://appstoreconnect.apple.com) that you can sign in
   and that **Agreements, Tax, and Banking** shows the Free Apps agreement as
   active. A free app needs no tax or banking details.
3. **Firebase CLI.** It's installed in `firebase/` as a dev dependency. Sign in
   and check which project it's aimed at:

   ```sh
   cd firebase
   npm install
   npx firebase login        # opens a browser; sign in with the project owner's Google account
   npx firebase use          # must print trackerheart-ed2ae
   ```

4. **Netlify.** In the Netlify dashboard, open the site › **Site configuration ›
   Build & deploy › Continuous deployment** and check:
   - **Base directory** is `web` (the app moved there in the monorepo change).
   - **Production branch** is `main`.
   - Whether **auto publishing** is on. If it is, pushing to `main` in R1
     deploys the new web app straight away. That's safe: the new web app works
     against both the old and the new rules (D6).
5. **Support email.** The Privacy Policy and both store listings give
   `support@trackerheart.com` as the contact. Send it a test message and check
   it arrives somewhere you read.
6. **A test Google account for reviewers.** Apple and Google reviewers need a
   way to sign in. Create a new Google account just for them (not your own),
   with 2-Step Verification off so a reviewer can sign in with only the
   password. Save its address and password in your password manager.
7. **Password manager entries.** You'll keep these there and never in the repo:
   Apple's `.p8` key (from S2), the reviewers' Google account (step 6), and the
   Android upload keystore and its passwords (R6).

## R1. Merge

1. Check that every test suite passes on `sign-in-providers`. The `firebase/`
   tests need Java 21 or later, and `./gradlew` needs `JAVA_HOME` set to Android
   Studio's bundled JDK (S1 in `docs/android-tasks.md`), which covers both:

   ```sh
   cd web && nvm use && npm test && npm run lint && npm run build
   cd ../firebase && npm test
   cd ../android && ./gradlew test assembleDebug
   ```

   Also run ⌘U in Xcode for iOS, and `./gradlew connectedDebugAndroidTest` with
   an emulator running for Android.

2. Run `git status` and commit or discard anything left over, so the working
   tree is clean.
3. Bring the branch up to date with `main`:

   ```sh
   git switch main
   git pull
   git switch sign-in-providers
   git rebase main
   ```

   If `main` hasn't moved, Git says the branch is up to date. If a commit
   conflicts, Git stops on it: fix the files it lists, `git add` them, then
   `git rebase --continue`. `git rebase --abort` puts everything back as it was.

4. If the rebase changed anything, run the tests in step 1 again.
5. Merge without squashing, so each task's commit survives. Either:
   - **Through GitHub:** `git push --force-with-lease origin sign-in-providers`
     (a rebased branch needs a force push; `--force-with-lease` refuses if the
     remote has commits you don't), open a pull request into `main`, and merge
     it with **Create a merge commit** from the merge button's menu, not
     **Squash and merge**.
   - **Locally:**

     ```sh
     git switch main
     git merge --no-ff sign-in-providers
     git push origin main
     ```

6. If Netlify auto-publishes `main`, open the site's **Deploys** tab and wait
   for the new deploy to show **Published**. If the build fails, the previous
   deploy stays live: open the failed deploy to read its log.

## R2. Enforce

After this step, only Google and Apple users can read or write. Nothing released
signs in anonymously, so no one is locked out.

1. Deploy the merged rules:

   ```sh
   git switch main
   git pull
   cd firebase
   npx firebase use          # must print trackerheart-ed2ae
   npm run deploy:rules
   ```

   It checks the rules before uploading them, so a mistake stops the deploy with
   nothing changed. It ends with "Deploy complete!".

2. In the [Firebase console](https://console.firebase.google.com) › **Firestore
   Database › Rules**, check that the editor shows the new rules (the comment at
   the top describes Google and Apple sign-in) and today's publish time. The
   list of earlier versions beside the editor is how you'd roll back: open the
   previous version and publish it again.
3. **Authentication › Sign-in method › Anonymous**: turn off **Enable**, then
   **Save**. Leave **Apple** and **Google** enabled.
4. Do the short re-check from task 16: sign in on the web, iOS and Android and
   save one change in each. If saves fail, roll the rules back (step 2) and turn
   Anonymous back on, then find out why before trying again.

## R3. Delete the test data

This can't be undone, and Firestore has no backups unless you set them up.

1. Optional, if you want the launch to start empty: in each app, sign in with
   each test Google account and Apple ID you used, and use **Delete Account** on
   the Account screen. Doing it in the app, not the console, also tests the
   delete flow and revokes the Apple token. (Deleting an Apple-ID user in the
   console leaves Trackerheart listed on that Apple ID; remove it on an iPhone
   under **Settings › your name › Sign-In & Security › Sign in with Apple**.)
2. Delete every Firestore document that's left. That's the four collections
   `Games`, `ShareCodes`, `Characters` and `GameCharacters`:

   ```sh
   cd firebase
   npx firebase use          # must print trackerheart-ed2ae
   npx firebase firestore:delete --all-collections --project trackerheart-ed2ae
   ```

   It asks for confirmation; answer yes. Or, in the console, **Firestore
   Database › Data**, open each collection's ⋮ menu › **Delete collection**.

3. Refresh **Firestore Database › Data** and check that no collections are left.
4. **Authentication › Users**: delete the anonymous users. They show
   `(anonymous)` in the **Identifier** column, with no provider icon. Tick them
   and delete the selected users. If there are too many pages to do by hand, ask
   Claude for a short Firebase Admin SDK script that deletes every user with no
   linked provider.

## R4. Ship and check the web app

If R1 published the site, this step is the check. Otherwise, deploy it now:
Netlify › the site › **Deploys › Trigger deploy › Deploy site**, and wait for
**Published**.

In a private browser window on `https://trackerheart.com`:

1. Signed out, Home shows "Sign in with Apple" and "Sign in with Google" and a
   Privacy Policy link. `/privacy`, `/license` and `/how-to-play` load, and
   `/account` goes back to Home.
2. Sign in with Google. Both lists are empty. Create a Game and a Character, and
   join the Character to the Game with its Invite Code.
3. Open **Account**: it names Google and your email. Link Apple, sign out, then
   sign in with Apple: the same Game and Character appear.
4. In a second browser, sign in with the same account and check that a save in
   one shows up in the other.
5. If a sign-in popup fails with `auth/unauthorized-domain`, add the domain
   under Firebase's **Authentication › Settings › Authorized domains** (S3).
6. Delete the test account from **Account › Delete Account** if you want the
   launch to start empty.

## R5. Privacy and store paperwork

The apps collect an email address, a user ID (the Firebase uid and the Apple or
Google account ID) and the names users type into Games and Characters. Every
form below must say the same as the Privacy Policy at
`https://trackerheart.com/privacy`.

### Google sign-in consent screen

1. [Google Cloud console](https://console.cloud.google.com), project
   **trackerheart-ed2ae** › **Google Auth Platform › Branding**. Set **Privacy
   policy link** to `https://trackerheart.com/privacy`, check that **App home
   page** is `https://trackerheart.com`, and **Save**.
2. **Audience**: under **Publishing status: Testing**, choose **Publish app**
   and confirm. The status becomes **In production**, so any Google account can
   sign in, not just the test users from S1.
3. The app only asks for the basic scopes (email, profile and openid), so it
   doesn't need Google's full app verification. Because the consent screen shows
   an app name and logo, Google may still verify the branding first: check
   **Verification Center**, which says whether anything is needed and how long
   it will take (usually a few business days).
4. Sign in on the web with a Google account that isn't on the test-user list to
   confirm it works.

### App Store Connect

1. [App Store Connect](https://appstoreconnect.apple.com) › **Apps › + › New
   App**:
   - **Platforms:** iOS
   - **Name:** Trackerheart. Names must be unique on the App Store; if it's
     taken, pick a variant such as "Trackerheart for Daggerheart".
   - **Primary language:** English (U.S.)
   - **Bundle ID:** `com.trackerheart.TrackerHeart` (it's in the list because of
     the App ID from S2)
   - **SKU:** any internal ID you like, such as `trackerheart-ios`
   - **User access:** Full Access
2. **App Information**:
   - **Category:** your choice, for example **Utilities**, or **Games** with a
     subcategory such as **Role Playing**.
   - **Content Rights:** say the app contains third-party content (the
     Daggerheart SRD material) and that you have the rights to use it, under the
     Darrington Press Community Gaming License.
   - **Age Rating:** answer the questionnaire. The app has none of the listed
     content, so it should come out at the lowest rating.
3. **App Privacy**:
   - **Privacy Policy URL:** `https://trackerheart.com/privacy`
   - **Data Types › Get Started**, then "Yes, we collect data from this app",
     and tick:
     - **Contact Info › Email Address**
     - **Identifiers › User ID**
     - **User Content › Other User Content**, for the Game, Character, GM and
       player names. It's your call, but the Privacy Policy already says these
       are stored, so declaring them keeps the two in agreement.
   - For each type: used for **App Functionality** only, **linked** to the
     user's identity, and **not** used for tracking.
   - **Publish** the answers.
4. **Pricing and Availability:** price Free, and the countries to sell in.

### Google Play Console

1. [Play Console](https://play.google.com/console) › **Create app**: app name
   Trackerheart, default language English (United States), **App** or **Game**
   (your choice, as on the App Store), **Free**, and accept the declarations.
2. The app's **Dashboard** lists the setup tasks. Under **Policy and programs ›
   App content**:
   - **Privacy policy:** `https://trackerheart.com/privacy`
   - **App access:** "All or some functionality is restricted". Add
     instructions: "Tap Sign in with Google and use this account", with the
     reviewers' test Google account and password (Before you start, step 6).
   - **Ads:** No.
   - **Content rating:** fill in the questionnaire with the support email.
     Answer the questions about users interacting honestly: a GM sees the names
     and resources of the Characters that join their Game.
   - **Target audience and content:** 13 and over, or 18 and over. Choosing an
     age under 13 brings in Google's Families policies, which the app isn't
     built for.
   - **Data safety:**
     - Collects or shares user data: **Yes**. Encrypted in transit: **Yes**
       (Firebase uses HTTPS).
     - Account creation: users can create an account with **OAuth** (Sign in
       with Google and Apple). Delete account URL:
       `https://trackerheart.com/account`.
     - Data types: **Personal info › Email address**, **Personal info › User
       IDs**, and **App activity › Other user-generated content**. For each:
       collected, **not shared** (Firebase processes it for you, which Play
       doesn't count as sharing), not processed ephemerally, required, and used
       for **App functionality** and **Account management**.
     - Users can ask for their data to be deleted: **Yes**.
   - Government apps, financial features, health, and news: **No** or none.
3. **Grow users › Store presence › Main store listing:** short description (up
   to 80 characters), full description (up to 4,000), app icon (512×512 PNG),
   feature graphic (1024×500 PNG or JPEG), and at least 2 phone screenshots.
   **Store settings:** category, and `support@trackerheart.com` as the contact
   email.
4. **Device catalog** (under **Test and release › Reach and devices**): filter
   to tablets, select them all and **Exclude** them, since the app is phones
   only (see Mobile layout in `docs/requirements.md`).

## R6. First native releases

Release builds use the real Firebase project: the in-memory repository and auth
exist only in debug builds. Both platforms need a new build number for every
upload, even of the same version.

### iOS: TestFlight, then the App Store

1. In Xcode, **Trackerheart target › General › Identity**: **Version** is 1.0
   and **Build** is 1 for the first upload. Raise **Build** by one before every
   later upload.
2. Select the **Trackerheart** scheme and, as the run destination, **Any iOS
   Device (arm64)**.
3. **Product › Archive**. When it finishes, the Organizer opens with the archive
   selected.
4. **Distribute App › App Store Connect › Distribute**. Xcode signs it with your
   team (automatic signing) and uploads it.
5. App Store Connect › the app › **TestFlight**. The build shows **Processing**
   for 15 minutes to an hour, and Apple emails you when it's ready. If it says
   **Missing Compliance**, choose **Manage** and answer that the app uses only
   standard encryption that's exempt from export documentation (it only talks to
   Firebase over HTTPS). To skip this question in later uploads, add
   `ITSAppUsesNonExemptEncryption` set to `NO` to the app's `Info.plist`.
6. **TestFlight › Internal Testing › +**: create a group, add yourself, and add
   the build. Install the **TestFlight** app on your iPhone, accept the invite,
   and install Trackerheart from it.
7. On that build, sign in with Apple and with Google, check your data matches
   the web, and try Delete Account on a test account. Sign in with Apple only
   fully works in a signed build like this one, not in the simulator.
8. **App Store** tab › **iOS App 1.0**:
   - **Screenshots:** the 6.9-inch iPhone size (1320×2868 pixels portrait). Run
     the app in the largest iPhone simulator and save screenshots with ⌘S. The
     app is iPhone only, so no iPad screenshots are needed.
   - **Promotional Text** (optional), **Description**, **Keywords** (up to 100
     characters, comma-separated), **Support URL** (required; a page that leads
     to a way to contact you, such as `https://trackerheart.com/privacy`, which
     gives the support email) and **Copyright** (the year and your name or
     company).
   - **Build:** choose the build you tested in TestFlight.
   - **App Review Information:** tick **Sign-in required** and give the
     reviewers' test Google account. In **Notes**, add that Sign in with Apple
     works with any Apple ID, and how to try the app: create a Game, copy its
     Invite Code, create a Character and join the Game with it.
   - **Version Release:** choose **Manually release this version** for the first
     release, so you decide when it goes live.
9. **Add for Review**, then **Submit for Review**. Review usually takes one to
   three days. If Apple rejects the build, the reason is in **App Review**
   (Resolution Center). Fix it, raise the build number, upload again (steps 3
   and 4), choose the new build, and reply there.
10. Once it's approved, **Release This Version**. It can take up to a day to
    appear in App Store search.

### Android: internal testing, then production

1. In `android/app/build.gradle.kts`, `versionCode` is 1 and `versionName` is
   "1.0" for the first upload. Raise `versionCode` by one before every later
   upload; Play rejects a bundle that reuses one.
2. Create the upload key and the release bundle. In Android Studio, **Build ›
   Generate Signed App Bundle or APK › Android App Bundle › Next**, then
   **Create new…** under the key store path:
   - Save the key store **outside the repo**, for example
     `~/keys/trackerheart-upload.jks`.
   - Give it a strong password, the key alias `upload`, and a validity of at
     least 25 years.
   - Save the file and both passwords in your password manager. If you lose
     them, Google can reset the upload key, but only through a support request
     that takes days.

   Choose the **release** build variant and **Create**. The bundle is
   `android/app/release/app-release.aab`. Don't commit it.

3. Play Console › **Test and release › Testing › Internal testing › Create new
   release**. The first time, Play asks about app signing: accept **Use
   Google-generated key** (Play App Signing). Play keeps the key that signs what
   users install, and your upload key only proves an upload came from you.
4. Upload `app-release.aab`, add release notes, then **Next › Save and
   publish**. Internal releases are usually available within minutes.
5. Register the release signing keys with Firebase (S4 step 4), or Google and
   Apple sign-in fail in every install from Play:
   1. Play Console › **Test and release › App integrity › App signing**. Copy
      the **SHA-1** and **SHA-256** of both the **App signing key certificate**
      and the **Upload key certificate**.
   2. Firebase console › **Project settings › General › Trackerheart Android ›
      Add fingerprint**: add all four.
   3. Download `google-services.json` again into `android/app/`. If it changed,
      commit it, raise `versionCode`, and build and upload a new bundle (steps 2
      to 4, choosing the existing key store this time).
6. **Internal testing › Testers**: create an email list, add yourself, and save.
   Open the **opt-in link** on your Android phone, accept, and install
   Trackerheart from Play.
7. On that install, sign in with Google and with Apple, check your data matches
   the web, and try Delete Account on a test account.
8. **Organization accounts, and personal accounts made before November 2023,**
   skip to step 10.
9. **Closed test (new personal accounts only).** **Test and release › Testing ›
   Closed testing › Create track**, add at least 12 testers (an email list or a
   Google Group), and roll out the same bundle (**Add from library**). Each
   tester must accept the opt-in link and stay opted in for 14 days in a row.
   Then, on the **Dashboard**, **Apply for production**, and answer the
   questions about your test. Google's answer takes a few days.
10. **Test and release › Production › Create new release › Add from library**,
    pick the bundle you tested, choose the countries and regions under
    **Production › Countries / regions**, then **Next › Save › Go to overview ›
    Send for review**. The first review can take up to a week. When it's
    approved, the release goes live (or waits for you, if **Managed publishing**
    is on under **Publishing overview**).
