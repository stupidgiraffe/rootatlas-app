@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.vythera.modex.ui.screens

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.vythera.modex.BuildConfig
import com.vythera.modex.R
import com.vythera.modex.ui.components.Eyebrow
import com.vythera.modex.ui.components.FooterNote
import com.vythera.modex.ui.components.Hairline
import com.vythera.modex.ui.components.Masthead
import com.vythera.modex.ui.components.ModexButton
import com.vythera.modex.ui.components.ModexOutlineAction
import com.vythera.modex.ui.components.ScreenMargin
import com.vythera.modex.ui.components.SectionHeading
import com.vythera.modex.ui.components.StatusBarScrim
import com.vythera.modex.ui.theme.PanelShape
import com.vythera.modex.ui.theme.PillShape

private const val BUY_ME_A_COFFEE = "https://narzo7.gumroad.com/l/nhlevz"
private const val PROJECT_URL = "https://github.com/NikhilKain/Modex"

/**
 * The long-form explanation, set as a long-form article.
 *
 * The centred logo-and-title block is gone — centred type in a scrolling
 * document breaks the column every reader has just settled into. The mark now
 * sits at the head of the page at the same margin as the prose, and the
 * headings are eyebrows over rules like every other section in the app.
 */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    fun open(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 56.dp),
        ) {
            item {
                Column(
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(top = 6.dp),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .padding(start = ScreenMargin - 10.dp)
                            .size(44.dp)
                            .clip(PillShape)
                            .clickable(onClick = onBack)
                            .padding(11.dp),
                    )
                    Spacer(Modifier.height(18.dp))
                    Column(Modifier.padding(horizontal = ScreenMargin)) {
                        Image(
                            painter = painterResource(R.drawable.modex_logo),
                            contentDescription = null,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(PanelShape),
                        )
                        Spacer(Modifier.height(20.dp))
                        Masthead(
                            title = "Modex",
                            eyebrow = "Modules. Rooted. Better.",
                            standfirst = "Version ${BuildConfig.VERSION_NAME}",
                        )
                    }
                }
            }

            section(
                "What Modex is",
                "Finding root modules has always been a scavenger hunt. The Alt Repo has some. " +
                    "Googlers Repo has others. The LSPosed modules live in their own organisation. " +
                    "Everything published in the last few years is a GitHub topic nobody curates.\n\n" +
                    "Modex scrapes all of them into one searchable catalogue, then keeps watching " +
                    "the modules you care about so you find out when they change — which Magisk " +
                    "will not do for anything you installed from a forum thread.",
            )

            section(
                "Where the modules come from",
                "Two curated repositories, three module organisations, and a dozen sharded GitHub " +
                    "searches. You can switch any of them off, and add your own — anything " +
                    "publishing an MMRL-format modules.json works.\n\n" +
                    "Sources are scraped concurrently but independently. When a repo goes down, " +
                    "changes its schema, or rate-limits us, that costs exactly that repo: " +
                    "everything else still lands, the failing one keeps the modules it gave you " +
                    "last time, and the Sources screen says what broke. Half of these are " +
                    "community-run, so something usually is.",
            )

            section(
                "Why the count keeps rising",
                "GitHub caps any single search at 1000 results and allows only ten searches a " +
                    "minute. Modex works around the cap by splitting each query into star-count " +
                    "bands that partition the results exactly once, and works around the rate " +
                    "limit by crawling a slice per sync and remembering where it stopped.\n\n" +
                    "So the catalogue fills in over several refreshes rather than all at once. " +
                    "Home shows how far along it is. Adding a GitHub token in Settings triples " +
                    "the pace.",
            )

            section(
                "How updates are decided",
                "In order of authority:\n\n" +
                    "1. updateJson — the endpoint Magisk itself polls, declared by the module " +
                    "author. If a module publishes one, it is the truth.\n" +
                    "2. The repository index, when there is no updateJson.\n" +
                    "3. What you have — the installed versionCode read from /data/adb/modules when " +
                    "you grant root, or the version a module was at when you starred it when you " +
                    "do not.\n\n" +
                    "Comparison is on versionCode, because that is the field Magisk orders by. " +
                    "Plenty of modules ship versionCode=1 forever, so when it is missing or " +
                    "clearly unmaintained the version string is parsed instead — which catches " +
                    "authors who bump the version and forget the code.",
            )

            section(
                "What root is used for",
                "Root is optional and nothing asks for it until you do something that needs it.\n\n" +
                    "Granted, Modex reads /data/adb/modules to see what you actually have " +
                    "installed, and installs modules through your own root manager — Magisk, " +
                    "KernelSU or APatch — showing you that installer's own output rather than a " +
                    "spinner. Rebooting is always a separate, explicit tap.\n\n" +
                    "Modex never writes to the modules directory itself, never enables or disables " +
                    "anything behind your back, and holds no persistent root shell.",
            )

            section(
                "Privacy",
                "No account, no analytics, no advertising SDK, no location access. Your watchlist, " +
                    "settings and cached catalogue never leave the device.\n\n" +
                    "Modex talks to the module repositories you have enabled and nothing else. A " +
                    "GitHub token, if you add one, is stored on the device and sent only to " +
                    "api.github.com.",
            )

            section(
                "A word of caution",
                "Modules run as root. A malicious one can do anything to your device. Modex indexes " +
                    "what the ecosystem publishes — including thousands of repositories nobody has " +
                    "reviewed — and marks which entries came from a curated repo, but it cannot " +
                    "vouch for any of them.\n\n" +
                    "Install things you have reason to trust, from authors you have reason to " +
                    "trust, and keep a way to recover your device.",
            )

            item {
                Column(Modifier.padding(horizontal = ScreenMargin)) {
                    Spacer(Modifier.height(40.dp))
                    Eyebrow("Support Modex", color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Free, no ads, no tracking. If it saved you trawling four repos by hand, a " +
                            "coffee genuinely helps.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    ModexButton(
                        label = "Buy me a coffee",
                        icon = Icons.Rounded.Coffee,
                        onClick = { open(BUY_ME_A_COFFEE) },
                        modifier = Modifier.fillMaxWidth(),
                        container = MaterialTheme.colorScheme.tertiary,
                        content = MaterialTheme.colorScheme.onTertiary,
                    )
                    Spacer(Modifier.height(12.dp))
                    ModexOutlineAction(
                        label = "Source on GitHub",
                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                        onClick = { open(PROJECT_URL) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            item {
                Spacer(Modifier.height(40.dp))
                FooterNote(
                    "Modex is not affiliated with Magisk, LSPosed, KernelSU or APatch. All module " +
                        "content belongs to its authors.\n\nBuilt by Vythera",
                )
            }
        }
        StatusBarScrim()
    }
}

/** Section blocks are identical, so they are generated rather than repeated. */
private fun LazyListScope.section(title: String, body: String) = item {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenMargin),
    ) {
        Spacer(Modifier.height(36.dp))
        SectionHeading(title)
        Spacer(Modifier.height(4.dp))
        Hairline()
        Spacer(Modifier.height(16.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
