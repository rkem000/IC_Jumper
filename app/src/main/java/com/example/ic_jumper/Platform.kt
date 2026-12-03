package com.example.ic_jumper
class Platform(var x: Float, var y: Float, var speed: Float = 0f) {
    val moving: Boolean get() = speed != 0f
}
