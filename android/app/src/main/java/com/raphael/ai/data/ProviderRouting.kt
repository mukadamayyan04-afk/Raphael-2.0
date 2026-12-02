package com.raphael.ai.data

/** Pure routing policy: automatic mode follows saved priority; provider-only mode never falls back. */
fun providerCandidates(
    configs: Map<Provider, ProviderConfig>,
    selected: Provider,
    onlySelected: Boolean
): List<Provider> {
    if (onlySelected) return listOf(selected).filter { configs[it]?.enabled == true }
    return configs.filterValues { it.enabled }.keys.sortedWith(
        compareBy<Provider> { configs[it]?.priority ?: it.ordinal }.thenBy { it.ordinal }
    )
}
