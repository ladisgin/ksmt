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
    private fun KContext.functions() = listOf(
        mkRealSinNoSimplify(mkRealPi()),
        mkRealCosNoSimplify(mkRealPi()),
        mkRealTanNoSimplify(mkRealPi()),
        mkRealCotNoSimplify(mkRealNum(1)),
        mkRealSecNoSimplify(mkRealPi()),
        mkRealCscNoSimplify(mkRealNum(1)),
        mkRealAsinNoSimplify(mkRealNum(0)),
        mkRealAcosNoSimplify(mkRealNum(1)),
        mkRealAtanNoSimplify(mkRealNum(0)),
        mkRealAcotNoSimplify(mkRealNum(1)),
        mkRealAsecNoSimplify(mkRealNum(1)),
        mkRealAcscNoSimplify(mkRealNum(1)),
        mkRealExpNoSimplify(mkRealNum(0))
    )

    @Test
    fun preserveUnsimplifiedTranscendentalTermsAcrossContexts() {
        fun KContext.expression() = mkArithSubNoSimplify(functions())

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
                for ((original, expected) in source.functions().zip(target.functions())) {
                    assertEquals(expected.decl, transfer(original.decl, target))
                    val symbol = source.mkFuncDecl(original.decl.name, source.realSort, listOf(source.realSort))
                    assertIs<KUninterpretedFuncDecl<*>>(transfer(symbol, target))
                }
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
