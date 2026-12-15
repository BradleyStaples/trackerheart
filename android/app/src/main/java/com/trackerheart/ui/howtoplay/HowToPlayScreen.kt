package com.trackerheart.ui.howtoplay

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trackerheart.R
import com.trackerheart.ui.components.FooterScreen
import com.trackerheart.ui.components.TrackerScaffold
import com.trackerheart.ui.theme.BrandGoldLight
import com.trackerheart.ui.theme.BrandGray
import com.trackerheart.ui.theme.BrandTeal
import com.trackerheart.ui.theme.LinkStyles
import com.trackerheart.ui.theme.TrackerheartTheme

/**
 * The How To Play screen: a walkthrough of the app for a GM and a player, with
 * a screenshot of each step. Ported from web/src/pages/how-to-play.tsx. Its
 * footer leaves out the How To Play link.
 *
 * The screenshots follow one example: the GM Rowan runs a Game called
 * Sablewood, and the player Jules joins it with a Character called Marlowe
 * Fablewind.
 */
@Composable
fun HowToPlayScreen(onUp: () -> Unit, onFooterClick: (FooterScreen) -> Unit) {
    TrackerScaffold(
        subtitle = stringResource(R.string.how_to_play),
        onUp = onUp,
        footerScreen = FooterScreen.HowToPlay,
        onFooterClick = onFooterClick,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            HtmlText(R.string.how_to_play_intro)

            SectionHeading(R.string.how_to_play_getting_started)

            StepHeading(R.string.how_to_play_sign_in)
            HtmlText(R.string.how_to_play_sign_in_text)
            Screenshot(
                R.drawable.how_to_play_sign_in,
                stringResource(R.string.how_to_play_sign_in_description),
            )

            StepHeading(R.string.how_to_play_find_your_way)
            Text(stringResource(R.string.how_to_play_find_your_way_text))
            Screenshot(
                R.drawable.how_to_play_home_empty,
                stringResource(R.string.how_to_play_home_empty_description),
            )

            Divider()
            SectionHeading(R.string.how_to_play_for_the_gm)

            StepHeading(R.string.how_to_play_create_game)
            HtmlText(R.string.how_to_play_create_game_text)
            Screenshot(
                R.drawable.how_to_play_new_game,
                stringResource(R.string.how_to_play_new_game_description),
            )

            StepHeading(R.string.how_to_play_share_code)
            HtmlText(R.string.how_to_play_share_code_text)
            Screenshot(
                R.drawable.how_to_play_game,
                stringResource(R.string.how_to_play_game_description, SpacedInviteCode),
            )

            StepHeading(R.string.how_to_play_set_fear)
            HtmlText(R.string.how_to_play_set_fear_text)
            HtmlText(R.string.how_to_play_watch_table_text)
            Screenshot(
                R.drawable.how_to_play_game_with_character,
                stringResource(R.string.how_to_play_game_with_character_description),
            )

            Divider()
            SectionHeading(R.string.how_to_play_for_players)

            StepHeading(R.string.how_to_play_create_character)
            HtmlText(R.string.how_to_play_create_character_text)
            HtmlText(R.string.how_to_play_mark_resources_text)
            Screenshot(
                R.drawable.how_to_play_new_character,
                stringResource(R.string.how_to_play_new_character_description),
            )

            StepHeading(R.string.how_to_play_join_game)
            HtmlText(R.string.how_to_play_join_game_text)
            Screenshot(
                R.drawable.how_to_play_join_game,
                stringResource(R.string.how_to_play_join_game_description, InviteCode),
            )

            StepHeading(R.string.how_to_play_play)
            HtmlText(R.string.how_to_play_play_text)
            Screenshot(
                R.drawable.how_to_play_character_in_game,
                stringResource(R.string.how_to_play_character_in_game_description),
            )

            Divider()
            SectionHeading(R.string.how_to_play_good_to_know)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BulletItem(R.string.how_to_play_tip_save)
                BulletItem(R.string.how_to_play_tip_discard)
                BulletItem(R.string.how_to_play_tip_one_game)
                BulletItem(R.string.how_to_play_tip_delete)
                BulletItem(R.string.how_to_play_tip_account)
                BulletItem(R.string.how_to_play_tip_email_in_use)
            }
            Text(stringResource(R.string.how_to_play_reopen_text))
            Screenshot(
                R.drawable.how_to_play_home,
                stringResource(R.string.how_to_play_home_description),
            )
        }
    }
}

/** The Invite Code shown in the screenshots. */
private const val InviteCode = "UJEZ9A"

/** The Invite Code as the Game screen shows it, with spaces between the characters. */
private val SpacedInviteCode = InviteCode.toList().joinToString(" ")

/** A string resource holding HTML, for its bold words and teal-light links. */
@Composable
private fun HtmlText(@StringRes id: Int) {
    Text(AnnotatedString.fromHtml(stringResource(id), linkStyles = LinkStyles))
}

/** A section heading, such as "For the GM". */
@Composable
private fun SectionHeading(@StringRes id: Int) {
    Text(
        text = stringResource(id),
        style = MaterialTheme.typography.titleLarge,
        color = BrandGoldLight,
        modifier = Modifier
            .padding(top = 8.dp)
            .semantics { heading() },
    )
}

/** A numbered step under Getting started, For the GM or For players. */
@Composable
private fun StepHeading(@StringRes id: Int) {
    Text(
        text = stringResource(id),
        style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, lineHeight = 24.sp),
        color = BrandGoldLight,
        modifier = Modifier.semantics { heading() },
    )
}

/** A screenshot of the app, framed like the web page's, with a description for TalkBack. */
@Composable
private fun Screenshot(@DrawableRes image: Int, description: String) {
    val shape = RoundedCornerShape(8.dp)
    Image(
        painter = painterResource(image),
        contentDescription = description,
        contentScale = ContentScale.FillWidth,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .shadow(16.dp, shape)
            .clip(shape)
            .border(2.dp, BrandGray, shape),
    )
}

/** A teal rule between the sections. */
@Composable
private fun Divider() {
    HorizontalDivider(
        thickness = 2.dp,
        color = BrandTeal,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

/** An item in the Good to know list. */
@Composable
private fun BulletItem(@StringRes id: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("•", modifier = Modifier.clearAndSetSemantics {})
        HtmlText(id)
    }
}

@Preview(showSystemUi = true)
@Composable
private fun HowToPlayScreenPreview() {
    TrackerheartTheme {
        HowToPlayScreen(onUp = {}, onFooterClick = {})
    }
}
