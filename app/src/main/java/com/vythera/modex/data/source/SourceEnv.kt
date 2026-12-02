package com.vythera.modex.data.source

import com.vythera.modex.core.net.RequestBudget

/**
 * What every source in one sync shares.
 *
 * The budgets are the reason this exists: GitHub's limits are per account, so
 * they have to be shared across sources rather than owned by each one. Search
 * and core are separate ceilings, hence separate budgets.
 */
class SourceEnv(
    val githubToken: String? = null,
    val searchBudget: RequestBudget = RequestBudget.search(githubToken),
    val coreBudget: RequestBudget = RequestBudget.core(githubToken),
)
