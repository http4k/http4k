package org.http4k.fanbelt.store.memory

import org.http4k.fanbelt.store.DocumentStorageContract

class InMemoryDocumentStorageTest : DocumentStorageContract() {
    override val storage = InMemoryDocumentStorage()
}
