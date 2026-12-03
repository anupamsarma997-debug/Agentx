package com.example

import com.example.data.local.security.InMemorySecureTokenStore
import com.example.domain.publishing.GraphApiMetaPublisher
import com.example.domain.publishing.PublishResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Publishing must fail closed: sandbox/local simulations are never successful live posts.
 */
class MetaPublisherNoFalseSuccessTest {

    @Test
    fun `facebook missing token is not reported as published`() = runTest {
        val publisher = GraphApiMetaPublisher(InMemorySecureTokenStore())
        val result = publisher.publishFacebookPost(
            pageId = "123456789",
            content = "MyThikana test",
            linkUrl = null,
            imageUrl = null
        )
        assertTrue(result is PublishResult.Failure || result is PublishResult.Disabled)
        assertTrue(result !is PublishResult.Success)
    }

    @Test
    fun `facebook sandbox identifiers are explicitly disabled`() = runTest {
        val publisher = GraphApiMetaPublisher(InMemorySecureTokenStore())
        val result = publisher.publishFacebookPost(
            pageId = "fb_page_demo",
            content = "MyThikana test",
            linkUrl = null,
            imageUrl = null
        )
        assertTrue(result is PublishResult.Disabled)
        assertTrue(result !is PublishResult.Success)
    }

    @Test
    fun `instagram sandbox account is explicitly disabled`() = runTest {
        val publisher = GraphApiMetaPublisher(InMemorySecureTokenStore())
        val result = publisher.publishInstagramPhoto(
            instagramAccountId = "ig_demo_account",
            imageUrl = "https://example.com/photo.jpg",
            caption = "MyThikana test"
        )
        assertTrue(result is PublishResult.Disabled)
        assertTrue(result !is PublishResult.Success)
    }

    @Test
    fun `instagram local media is not reported as published`() = runTest {
        val store = InMemorySecureTokenStore().apply {
            saveToken("meta_page_access_token", "real-looking-token-value")
        }
        val publisher = GraphApiMetaPublisher(store)
        val result = publisher.publishInstagramPhoto(
            instagramAccountId = "123456789",
            imageUrl = "/data/user/0/app/files/local-photo.jpg",
            caption = "MyThikana test"
        )
        assertTrue(result is PublishResult.Failure || result is PublishResult.Disabled)
        assertTrue(result !is PublishResult.Success)
    }

    @Test
    fun `instagram mock reel is explicitly disabled`() = runTest {
        val publisher = GraphApiMetaPublisher(InMemorySecureTokenStore())
        val result = publisher.publishInstagramReel(
            instagramAccountId = "123456789",
            videoUrl = "mock://local-reel",
            caption = "MyThikana test"
        )
        assertTrue(result is PublishResult.Disabled)
        assertTrue(result !is PublishResult.Success)
    }
}
