package cat.mona.kittin.compiler.utils

import org.jetbrains.kotlin.ir.IrFileEntry
import org.jetbrains.kotlin.ir.LineAndColumn
import org.jetbrains.kotlin.ir.SourceRangeInfo
import org.jetbrains.kotlin.ir.UNDEFINED_COLUMN_NUMBER
import org.jetbrains.kotlin.ir.UNDEFINED_LINE_AND_COLUMN
import org.jetbrains.kotlin.ir.UNDEFINED_LINE_NUMBER
import org.jetbrains.kotlin.ir.UNDEFINED_OFFSET
import kotlin.uuid.Uuid

class KittinFileElement : IrFileEntry {
    override val name: String = Uuid.random().toString()
    override val maxOffset: Int = UNDEFINED_OFFSET
    override val lineStartOffsets: IntArray = IntArray(0)
    override val firstRelevantLineIndex: Int = UNDEFINED_OFFSET

    override fun getSourceRangeInfo(
        beginOffset: Int,
        endOffset: Int,
    ): SourceRangeInfo = TODO()

    override fun getLineNumber(offset: Int): Int = UNDEFINED_LINE_NUMBER
    override fun getColumnNumber(offset: Int): Int = UNDEFINED_COLUMN_NUMBER

    override fun getLineAndColumnNumbers(offset: Int): LineAndColumn = UNDEFINED_LINE_AND_COLUMN
}