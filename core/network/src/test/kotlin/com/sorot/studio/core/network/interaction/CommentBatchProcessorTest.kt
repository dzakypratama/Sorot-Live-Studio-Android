package com.sorot.studio.core.network.interaction

import com.google.common.truth.Truth.assertThat
import com.sorot.studio.core.domain.model.LiveComment
import com.sorot.studio.core.domain.usecase.FilterCommentUseCase
import kotlinx.coroutines.test.runTest
import org.junit.Test

class CommentBatchProcessorTest {

    @Test
    fun `handles 300 rapid comments while capping local buffer at 200 and filtering blocked keywords`() = runTest {
        val processor = CommentBatchProcessor(
            filterCommentUseCase = FilterCommentUseCase(),
            batchWindowMs = 200L,
            maxBufferSize = 200,
        )
        processor.updateBlockedKeywords(listOf("spamlink"))

        repeat(300) { idx ->
            processor.enqueueComment(
                LiveComment(
                    id = "c-$idx",
                    authorId = "u-$idx",
                    authorName = "User $idx",
                    authorHandle = "user$idx",
                    body = if (idx % 10 == 0) "Klik SPAMLINK sekarang" else "Halo komentar $idx",
                    timestampEpochMs = idx.toLong(),
                ),
            )
        }

        processor.flushNow()
        val stored = processor.comments.value
        assertThat(stored.size).isEqualTo(200)
        assertThat(stored.none { it.body.contains("SPAMLINK", ignoreCase = true) }).isTrue()
        assertThat(stored.last().id).isEqualTo("c-299")
    }

    @Test
    fun `blocks user and immediately purges existing comments from buffer`() {
        val processor = CommentBatchProcessor(FilterCommentUseCase())
        processor.enqueueComment(LiveComment("1", "bad_u", "Bad", "bad", "halo", 1L))
        processor.enqueueComment(LiveComment("2", "good_u", "Good", "good", "mantap", 2L))
        processor.flushNow()

        processor.blockUser("bad_u")
        processor.enqueueComment(LiveComment("3", "bad_u", "Bad", "bad", "lagi", 3L))
        processor.flushNow()

        assertThat(processor.comments.value.map { it.id }).containsExactly("2")
    }
}
