package org.http4k.fanbelt.store.jooq

import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.jooq.tools.jdbc.JDBCUtils
import java.sql.Connection

internal fun Connection.dsl(): DSLContext = DSL.using(this, JDBCUtils.dialect(this))
