package com.vythera.modex

import com.vythera.modex.data.source.BuiltInSources
import com.vythera.modex.data.source.GitHubRepos
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertFalse
import org.junit.Test

class DiscoveryReliabilityTest {
    @Test
    fun `pasted multiline GitHub token does not crash the HTTP request builder`() {
        val headers = GitHubRepos.authHeaders("ghp_abc123\nDEF456\r\n ")
        assertEquals("Bearer ghp_abc123DEF456", headers["Authorization"])
        assertFalse(headers["Authorization"].orEmpty().contains('\n'))
        assertFalse(headers["Authorization"].orEmpty().contains('\r'))
    }

    @Test
    fun `anonymous GitHub discovery remains possible`() {
        assertFalse(GitHubRepos.authHeaders(null).containsKey("Authorization"))
        assertFalse(GitHubRepos.authHeaders(" \n\r ").containsKey("Authorization"))
    }

    @Test
    fun `forks are kept as separate discoverable projects`() {
        val descriptor = BuiltInSources.all.first { it.id == "gh-magisk-module" }
        val repo = Json.parseToJsonElement(
            """{"full_name":"person/useful-module-fork","name":"useful-module-fork",
               "fork":true,"size":100,"owner":{"login":"person"},"stargazers_count":7,
               "default_branch":"main","html_url":"https://github.com/person/useful-module-fork",
               "description":"Useful maintained fork","topics":["magisk-module"]}"""
        ).jsonObject
        val parsed = GitHubRepos.parseRepo(repo, descriptor)
        assertNotNull(parsed)
        assertEquals("person/useful-module-fork", parsed!!.moduleId)
    }
}
