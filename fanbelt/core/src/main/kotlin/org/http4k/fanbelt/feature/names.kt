package org.http4k.fanbelt.feature

import dev.forkhandles.values.StringValue
import dev.forkhandles.values.StringValueFactory
import dev.forkhandles.values.regex

/**
 * An operation's name, as events report it: the property it's declared as.
 */
class OperationName private constructor(value: String) : StringValue(value) {
    companion object : StringValueFactory<OperationName>(::OperationName, "[a-z][A-Za-z0-9]{0,60}".regex)
}

/**
 * A visit's name, as events report it: the property it's declared as.
 */
class VisitName private constructor(value: String) : StringValue(value) {
    companion object : StringValueFactory<VisitName>(::VisitName, "[a-z][A-Za-z0-9]{0,60}".regex)
}
