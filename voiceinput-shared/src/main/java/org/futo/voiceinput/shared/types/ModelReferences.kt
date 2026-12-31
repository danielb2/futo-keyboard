package org.futo.voiceinput.shared.types

/** Returns the removed models that have no reference left in the remaining set. */
fun unreferencedModels(removedModels: Collection<String>, remainingModels: Collection<String>): Set<String> {
    return removedModels.toSet() - remainingModels.toSet()
}
