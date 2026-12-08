package org.http4k.fanbelt

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.fanbelt.bus.ChannelName
import org.http4k.fanbelt.bus.Interest
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.infrastructure.RedrawLimit
import org.http4k.fanbelt.input.FieldName
import org.http4k.fanbelt.page.RegionId
import org.http4k.fanbelt.presence.ConnectionId
import org.http4k.fanbelt.presence.PresenceMember
import org.http4k.fanbelt.state.StateName
import org.http4k.fanbelt.store.Cursor
import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.format.ConfigurableMoshi
import org.http4k.format.standardConfig
import org.http4k.testing.Approver
import org.http4k.testing.JsonApprovalTest
import org.http4k.testing.assertApproved
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.util.UUID

internal data class EveryValue(
    val region: RegionId = RegionId.of("region"),
    val topic: Topic = Topic.of("topic"),
    val tenant: TenantId = TenantId.of("tenant"),
    val field: FieldName = FieldName.of("field"),
    val state: StateName = StateName.of("state"),
    val channel: ChannelName = ChannelName.of("channel"),
    val interest: Interest = Interest.of("interest"),
    val connection: ConnectionId = ConnectionId.of(UUID(0, 2)),
    val member: PresenceMember = PresenceMember.of("member"),
    val cursor: Cursor = Cursor.of(3),
    val table: TableName = TableName.of("table"),
    val limit: RedrawLimit = RedrawLimit.of(4),
)

@ExtendWith(JsonApprovalTest::class)
class FanbeltMappingsTest {
    private val json = ConfigurableMoshi(standardConfig().withFanbeltMappings().done())

    @Test
    fun `every value type in the library writes as its bare value and reads back`(approver: Approver) {
        val written = json.asFormatString(EveryValue())

        approver.assertApproved(written, APPLICATION_JSON)
        assertThat(json.asA<EveryValue>(written), equalTo(EveryValue()))
    }
}
