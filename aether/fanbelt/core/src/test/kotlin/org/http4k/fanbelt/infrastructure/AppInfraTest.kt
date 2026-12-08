package org.http4k.fanbelt.infrastructure

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.sameInstance
import org.http4k.fanbelt.store.memory.InMemoryDocumentStorage
import org.junit.jupiter.api.Test

class AppInfraTest {
    @Test
    fun `storage is built from the runtime the infrastructure is given`() {
        val runtime = AppRuntime().withEvents {}
        var handed: AppRuntime? = null

        AppInfra(runtime) { given -> InMemoryDocumentStorage().also { handed = given } }

        assertThat(handed, sameInstance(runtime))
    }
}
