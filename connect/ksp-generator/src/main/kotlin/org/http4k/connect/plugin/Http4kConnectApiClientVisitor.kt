package org.http4k.connect.plugin

import com.google.devtools.ksp.ApiFeatures
import com.google.devtools.ksp.getAllSuperTypes
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSNode
import com.google.devtools.ksp.symbol.KSType
import com.google.devtools.ksp.symbol.KSTypeReference
import com.google.devtools.ksp.visitor.KSEmptyVisitor
import com.squareup.kotlinpoet.FileSpec
import java.util.Locale.ROOT

class Http4kConnectApiClientVisitor(apiFeatures: ApiFeatures, private val log: (Any?) -> Unit) :
    KSEmptyVisitor<List<KSAnnotated>, List<FileSpec>>(apiFeatures) {
    override fun visitClassDeclaration(classDeclaration: KSClassDeclaration, data: List<KSAnnotated>) =
        classDeclaration.http4kConnectActionTypes.map(KSTypeReference::resolve).map {
            log(
                "Processing http4k-connect adapter: " + classDeclaration.simpleName.asString() +
                    " with action type: $it"
            )
            FileSpec.builder(
                it.declaration.packageName.asString(),
                classDeclaration.simpleName.asString().lowercase(ROOT) + "Extensions"
            )
                .apply {
                    data.filterForActionsOf(it)
                        .flatMap { it.accept(Http4kConnectActionVisitor(apiFeatures, log), classDeclaration) }
                        .forEach(::addFunction)
                }
                .build()
        }.toList()

    override fun defaultHandler(node: KSNode, data: List<KSAnnotated>) = error("unsupported")
}

internal val KSClassDeclaration.http4kConnectActionTypes
    get() = getAllFunctions()
        .filter { it.simpleName.getShortName() == "invoke" }
        .map { it.parameters.first().type }

fun List<KSAnnotated>.filterForActionsOf(actionType: KSType) =
    filterIsInstance<KSClassDeclaration>().filter { decl ->
        val superTypes = decl.getAllSuperTypes().toList()

        if (superTypes.any { it.isError }) {
            return@filter false
        }

        superTypes.map(KSType::starProjection)
            .contains(actionType.starProjection())
    }
