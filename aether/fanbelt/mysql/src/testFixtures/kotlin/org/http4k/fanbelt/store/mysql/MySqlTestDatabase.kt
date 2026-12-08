package org.http4k.fanbelt.store.mysql

import com.mysql.cj.jdbc.MysqlDataSource
import org.http4k.fanbelt.store.SqlTestDatabase

/**
 * The test MySQL, with its tables made from [MySqlSchema].
 */
object MySqlTestDatabase : SqlTestDatabase {
    override fun dataSource() = MysqlDataSource().apply { setURL(mysqlUrl) }

    override val database = MySqlDatabase()
}
