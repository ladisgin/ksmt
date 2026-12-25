package io.ksmt.runner.serializer

import com.jetbrains.rd.framework.createAbstractBuffer
import io.ksmt.KAst
import io.ksmt.KContext
import io.ksmt.decl.KUninterpretedFuncDecl
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame

class RealTrigonometrySerializationTest {
    @Test
    fun preserveTrigonometricTermsAcrossContexts() {
        fun KContext.expression() = mkArithSubNoSimplify(
            listOf(mkRealSinNoSimplify(mkRealPi()), mkRealCosNoSimplify(mkRealPi()))
        )

        KContext().use { source ->
            KContext().use { target ->
                assertSame(target.expression(), transfer(source.expression(), target))
            }
        }
    }

    @Test
    fun distinguishBuiltinDeclarationsFromUninterpretedFunctions() {
        KContext().use { source ->
            KContext().use { target ->
                assertEquals(target.mkRealPiDecl(), transfer(source.mkRealPiDecl(), target))
                assertEquals(target.mkRealSinDecl(), transfer(source.mkRealSinDecl(), target))
                assertEquals(target.mkRealCosDecl(), transfer(source.mkRealCosDecl(), target))
                val sin = source.mkFuncDecl("sin", source.realSort, listOf(source.realSort))
                assertIs<KUninterpretedFuncDecl<*>>(transfer(sin, target))
            }
        }
    }

    private fun transfer(ast: KAst, target: KContext): KAst {
        val writer = AstSerializationCtx().apply { initCtx(ast.ctx) }
        val reader = AstSerializationCtx().apply { initCtx(target) }
        val buffer = createAbstractBuffer()
        AstSerializer(writer, buffer).serializeAst(ast)
        buffer.rewind()
        return AstDeserializer(reader, buffer).deserializeAst()
    }
}
