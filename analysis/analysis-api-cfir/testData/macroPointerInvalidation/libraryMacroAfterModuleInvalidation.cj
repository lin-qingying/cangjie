// WITH_STDLIB
macro package sample.pointer
import std.ast.*
public macro Identity(input: Tokens): Tokens {
    return input
}
