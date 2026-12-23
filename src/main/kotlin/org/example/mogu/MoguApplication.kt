package org.example.mogu

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication

@SpringBootApplication
@ConfigurationPropertiesScan
class MoguApplication

fun main(args: Array<String>) {
    runApplication<MoguApplication>(*args)
}
