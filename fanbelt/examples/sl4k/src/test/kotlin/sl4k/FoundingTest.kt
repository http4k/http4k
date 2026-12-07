package sl4k

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.core.Method.GET
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.CONFLICT
import org.http4k.core.Status.Companion.OK
import org.http4k.core.Status.Companion.SEE_OTHER
import org.http4k.core.body.form
import org.http4k.core.cookie.cookie
import org.http4k.fanbelt.tenancy.TenantId
import org.junit.jupiter.api.Test
import sl4k.domain.ChannelName
import sl4k.web.foundTeam
import sl4k.web.viewerCookie

class FoundingTest {
    private val app = ChatApp()
    private val ann = viewerCookie(viewerNamed("ann"))
    private val general = ChannelName.of("general")

    @Test
    fun `founding a team goes there, with its channels open`() {
        val founded = app.http(foundTeam(TenantId.of("globex"), general, ChannelName.of("random")))

        assertThat(founded.status, equalTo(SEE_OTHER))
        assertThat(founded.header("location"), equalTo("/teams/globex/"))
        assertThat(app.http(Request(GET, "/teams/globex/c/random").cookie(ann)).status, equalTo(OK))
    }

    @Test
    fun `a team whose name is taken isn't founded again`() {
        assertThat(app.http(foundTeam(TenantId.of("acme"), general)).status, equalTo(CONFLICT))
    }

    @Test
    fun `a team needs a name and a channel`() {
        assertThat(app.http(Request(POST, "/teams").form("team", "no spaces allowed").form("channel", "general")).status, equalTo(BAD_REQUEST))
        assertThat(app.http(Request(POST, "/teams").form("team", "globex")).status, equalTo(BAD_REQUEST))
    }
}
