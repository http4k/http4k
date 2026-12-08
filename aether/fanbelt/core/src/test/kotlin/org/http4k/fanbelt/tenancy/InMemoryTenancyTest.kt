package org.http4k.fanbelt.tenancy

import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.store.memory.InMemoryDocumentStorage
import org.http4k.format.AutoMarshallingJson

class InMemoryTenancyTest : TenancyContract() {
    override fun storage(runtime: AppRuntime, json: AutoMarshallingJson<*>) = InMemoryDocumentStorage()
}
