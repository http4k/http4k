package org.http4k.fanbelt.store

import org.http4k.fanbelt.events.FanbeltFailure

/**
 * Storage dropped a connection from its pool: clearing its tenant or closing it failed when a transaction ended.
 */
data class StorageConnectionDiscarded(override val cause: Throwable) : FanbeltFailure

/**
 * Releasing a lock shared across nodes failed, so it stays held until its session closes.
 */
data class LockReleaseFailed(val name: String, override val cause: Throwable) : FanbeltFailure

/**
 * The session that holds the locks shared across nodes dropped, and was opened again.
 */
data class LockSessionReopened(override val cause: Throwable) : FanbeltFailure
