package com.bilhaqtech.win11launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalculatorTest {

  private fun eval(expr: String) = evaluateExpression(expr)

  @Test
  fun `multiplication and division bind tighter than addition`() {
    assertEquals(14.0, eval("2+3*4")!!, 1e-9)
    assertEquals(4.0, eval("10-12/2")!!, 1e-9)
    assertEquals(7.0, eval("1+2*3")!!, 1e-9)
  }

  @Test
  fun `left to right within same precedence`() {
    assertEquals(5.0, eval("10-3-2")!!, 1e-9)
    assertEquals(2.0, eval("16/4/2")!!, 1e-9)
  }

  @Test
  fun `signs decimals and empty input`() {
    assertEquals(-2.0, eval("-5+3")!!, 1e-9)
    assertEquals(-6.0, eval("2*-3")!!, 1e-9)
    assertEquals(0.75, eval("1.5/2")!!, 1e-9)
    assertEquals(0.0, eval("")!!, 1e-9)
  }

  @Test
  fun `errors return null`() {
    assertNull(eval("5/0"))
    assertNull(eval("5+"))
    assertNull(eval("abc"))
  }

  @Test
  fun `result formatting`() {
    assertEquals("14", formatCalculatorResult(14.0))
    assertEquals("0.33333333", formatCalculatorResult(1.0 / 3))
    assertEquals("-2.5", formatCalculatorResult(-2.5))
  }
}
