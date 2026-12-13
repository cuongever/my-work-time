// jump3r: pure-Java port of the LAME MP3 encoder (LGPL), kept as its own library.
plugins {
    `java-library`
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "ISO-8859-1"
    options.release.set(11)
    options.isWarnings = false
}
