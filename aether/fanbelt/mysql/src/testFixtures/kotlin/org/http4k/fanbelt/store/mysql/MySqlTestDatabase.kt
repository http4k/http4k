package org.http4k.fanbelt.store.mysql

import com.mysql.cj.jdbc.MysqlDataSource
import org.http4k.fanbelt.store.SqlTestDatabase

object MySqlTestDatabase : SqlTestDatabase {
    override fun dataSource() = MysqlDataSource().apply { setURL(mysqlUrl) }

    override val database = MySqlDatabase()
}
