package todo.feature

import org.http4k.fanbelt.feature.Allowed
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.orElse
import org.http4k.fanbelt.input.FieldName
import org.http4k.fanbelt.tenancy.Tenancy
import todo.domain.todoTitle

/**
 * How a list is created, with its starter todos, and deleted, on whichever store the feature keeps its todos in.
 */
class TodoLists(todo: TodoFeature) : Tenancy<Todos, Unit>(todo) {
    val create by creating { todos, _, starters: List<String> ->
        val titles = starters.map { todoTitle(it, FieldName.of("starters")).orElse { refused -> return@creating refused } }
        titles.forEach(todos::add)
        Changes.none()
    }

    val delete by deleting { _, _ -> Allowed(Unit) }
}
