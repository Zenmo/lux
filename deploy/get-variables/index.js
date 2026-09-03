const configs = {
    main: (runNumber) => ({
        ENVIRONMENT: "main",
        TAG: `main-${runNumber}`,
        DOMAIN: "main.demo.lux.energy",
        SSH_HOST: "testpods.zenmo.com",
        SSH_HOST_ED25519_PUBLIC_KEY: "AAAAC3NzaC1lZDI1NTE5AAAAIHdaAqGEO3FCNQf9o7ButP6fnnssixPOm24Z3OoLByoK",
    }),
    pull_request: (runNumber, prNumber) => {
        const compoundNumber = `${prNumber}-${runNumber}`

        return {
            ENVIRONMENT: `pr-${compoundNumber}`,
            TAG: `pr-${compoundNumber}`,
            DOMAIN: `pr-${compoundNumber}.demo.lux.energy`,
            SSH_HOST: "testpods.zenmo.com",
            SSH_HOST_ED25519_PUBLIC_KEY: "AAAAC3NzaC1lZDI1NTE5AAAAIHdaAqGEO3FCNQf9o7ButP6fnnssixPOm24Z3OoLByoK",
        }
    },
}

/**
 * Called by @actions/github-script to get the variables for the build.
 *
 * @param {import("@actions/github/lib/context").Context} context
 */
module.exports = (context) => {
    if (context.eventName === "pull_request") {
        return configs.pull_request(context.runNumber, context.payload.pull_request.number)
    }

    const branch = context.ref.match(/refs\/heads\/(.+)/)[1]
    if (branch === "main" || branch === "pr-deploy") {
        return configs.main(context.runNumber)
    }

    throw Error(`Not deploying branch ${branch}`)
}
