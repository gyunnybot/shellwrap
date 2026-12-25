/**
 * 서브커맨드가 있는 도구 목록
 *
 * 계층별 사전 구조:
 * - 키: 서브커맨드 단어
 * - 값: 다음 계층 사전 (없으면 빈 객체)
 *
 * 예: git stash pop → { stash: { pop: {}, list: {}, apply: {} } }
 */

interface SubcommandDict {
  [key: string]: SubcommandDict;
}

/** 도구별 서브커맨드 사전 */
export const SUBCOMMAND_TOOLS: Record<string, SubcommandDict> = {
  // Git
  git: {
    add: {},
    commit: {},
    push: {},
    pull: {},
    fetch: {},
    merge: {},
    rebase: {},
    checkout: {},
    switch: {},
    branch: {},
    log: {},
    diff: {},
    status: {},
    show: {},
    reset: {},
    revert: {},
    cherry: { pick: {} },
    stash: { pop: {}, list: {}, apply: {}, drop: {}, clear: {}, show: {} },
    remote: { add: {}, remove: {}, rename: {}, show: {} },
    submodule: { add: {}, init: {}, update: {}, foreach: {} },
    bisect: { start: {}, bad: {}, good: {}, reset: {} },
    worktree: { add: {}, list: {}, remove: {} },
    tag: {},
    clone: {},
    init: {},
    config: {},
    clean: {},
    restore: {},
    mv: {},
    rm: {},
  },

  // Docker
  docker: {
    run: {},
    exec: {},
    build: {},
    pull: {},
    push: {},
    images: {},
    ps: {},
    logs: {},
    stop: {},
    start: {},
    restart: {},
    rm: {},
    rmi: {},
    inspect: {},
    compose: {
      up: {},
      down: {},
      build: {},
      logs: {},
      ps: {},
      exec: {},
      run: {},
      pull: {},
      restart: {},
      stop: {},
      start: {},
      config: {},
    },
    buildx: { build: {}, create: {}, use: {}, inspect: {}, ls: {} },
    image: { ls: {}, rm: {}, prune: {}, pull: {}, push: {}, build: {}, inspect: {} },
    container: { ls: {}, rm: {}, prune: {}, start: {}, stop: {}, exec: {}, logs: {}, inspect: {} },
    volume: { ls: {}, rm: {}, create: {}, prune: {}, inspect: {} },
    network: { ls: {}, rm: {}, create: {}, prune: {}, inspect: {}, connect: {}, disconnect: {} },
    system: { prune: {}, df: {}, info: {} },
  },

  'docker-compose': {
    up: {},
    down: {},
    build: {},
    logs: {},
    ps: {},
    exec: {},
    run: {},
    pull: {},
    restart: {},
    stop: {},
    start: {},
    config: {},
  },

  // Kubernetes
  kubectl: {
    get: {
      pods: {}, pod: {}, po: {},
      services: {}, service: {}, svc: {},
      deployments: {}, deployment: {}, deploy: {},
      nodes: {}, node: {},
      namespaces: {}, namespace: {}, ns: {},
      configmaps: {}, configmap: {}, cm: {},
      secrets: {}, secret: {},
      ingress: {}, ing: {},
      persistentvolumeclaims: {}, pvc: {},
      persistentvolumes: {}, pv: {},
      statefulsets: {}, sts: {},
      daemonsets: {}, ds: {},
      jobs: {}, job: {},
      cronjobs: {}, cj: {},
      replicasets: {}, rs: {},
      endpoints: {}, ep: {},
      events: {}, ev: {},
      all: {},
    },
    describe: {
      pods: {}, pod: {}, po: {},
      services: {}, service: {}, svc: {},
      deployments: {}, deployment: {}, deploy: {},
      nodes: {}, node: {},
      namespaces: {}, namespace: {}, ns: {},
      configmaps: {}, configmap: {}, cm: {},
      secrets: {}, secret: {},
    },
    delete: {
      pods: {}, pod: {}, po: {},
      services: {}, service: {}, svc: {},
      deployments: {}, deployment: {}, deploy: {},
      namespaces: {}, namespace: {}, ns: {},
      configmaps: {}, configmap: {}, cm: {},
      secrets: {}, secret: {},
    },
    apply: {},
    create: {},
    edit: {},
    logs: {},
    exec: {},
    port: { forward: {} },
    rollout: { status: {}, restart: {}, undo: {}, history: {} },
    scale: {},
    top: { pods: {}, nodes: {} },
    config: { view: {}, use: { context: {} }, current: { context: {} } },
    cluster: { info: {} },
  },

  // Package managers
  npm: {
    install: {},
    i: {},
    uninstall: {},
    update: {},
    outdated: {},
    list: {},
    ls: {},
    init: {},
    publish: {},
    pack: {},
    link: {},
    run: { dev: {}, build: {}, start: {}, test: {}, lint: {} },
    test: {},
    start: {},
    ci: {},
    audit: { fix: {} },
    cache: { clean: {} },
    config: { set: {}, get: {}, list: {} },
    version: {},
    exec: {},
    npx: {},
  },

  yarn: {
    add: {},
    remove: {},
    install: {},
    upgrade: {},
    outdated: {},
    list: {},
    init: {},
    publish: {},
    link: {},
    run: { dev: {}, build: {}, start: {}, test: {}, lint: {} },
    test: {},
    start: {},
    build: {},
    cache: { clean: {} },
    config: { set: {}, get: {} },
    version: {},
  },

  pnpm: {
    add: {},
    remove: {},
    install: {},
    i: {},
    update: {},
    outdated: {},
    list: {},
    ls: {},
    init: {},
    publish: {},
    link: {},
    run: { dev: {}, build: {}, start: {}, test: {}, lint: {} },
    test: {},
    start: {},
    build: {},
    exec: {},
    dlx: {},
    store: { prune: {} },
  },

  pip: {
    install: {},
    uninstall: {},
    freeze: {},
    list: {},
    show: {},
    search: {},
    download: {},
    cache: { purge: {} },
  },

  poetry: {
    install: {},
    add: {},
    remove: {},
    update: {},
    build: {},
    publish: {},
    run: {},
    shell: {},
    init: {},
    new: {},
    lock: {},
    export: {},
    env: { use: {}, info: {}, list: {} },
  },

  cargo: {
    build: {},
    run: {},
    test: {},
    bench: {},
    check: {},
    clean: {},
    doc: {},
    new: {},
    init: {},
    add: {},
    remove: {},
    update: {},
    publish: {},
    install: {},
    uninstall: {},
    search: {},
    fmt: {},
    clippy: {},
  },

  go: {
    build: {},
    run: {},
    test: {},
    get: {},
    install: {},
    mod: { init: {}, tidy: {}, download: {}, vendor: {} },
    fmt: {},
    vet: {},
    generate: {},
    clean: {},
    env: {},
    version: {},
  },

  // Cloud CLIs
  aws: {
    s3: { ls: {}, cp: {}, mv: {}, rm: {}, sync: {}, mb: {}, rb: {} },
    ec2: { describe: { instances: {} }, start: { instances: {} }, stop: { instances: {} }, run: { instances: {} } },
    ecs: { list: { clusters: {}, services: {}, tasks: {} }, describe: { clusters: {}, services: {}, tasks: {} } },
    lambda: { list: { functions: {} }, invoke: {}, update: { 'function-code': {} } },
    iam: { list: { users: {}, roles: {}, policies: {} } },
    cloudformation: { deploy: {}, describe: { stacks: {} }, create: { stack: {} }, delete: { stack: {} } },
    ecr: { get: { 'login-password': {} } },
    ssm: { get: { parameter: {} }, put: { parameter: {} } },
    sts: { get: { 'caller-identity': {} } },
    configure: {},
  },

  gcloud: {
    compute: { instances: { list: {}, create: {}, delete: {}, start: {}, stop: {} } },
    container: { clusters: { list: {}, create: {}, delete: {} } },
    app: { deploy: {}, browse: {} },
    functions: { deploy: {}, list: {}, delete: {} },
    run: { deploy: {}, services: { list: {} } },
    auth: { login: {}, configure: { docker: {} } },
    config: { set: {}, get: {}, list: {} },
    projects: { list: {}, create: {} },
    iam: { service: { accounts: { list: {}, create: {} } } },
  },

  az: {
    login: {},
    account: { set: {}, show: {}, list: {} },
    group: { create: {}, delete: {}, list: {} },
    vm: { create: {}, delete: {}, list: {}, start: {}, stop: {} },
    aks: { create: {}, delete: {}, list: {}, get: { credentials: {} } },
    acr: { login: {}, build: {} },
    webapp: { create: {}, deploy: {} },
    functionapp: { create: {}, deploy: {} },
    storage: { account: { create: {}, list: {} }, blob: { upload: {}, download: {} } },
  },

  // Other tools
  gh: {
    pr: { create: {}, list: {}, view: {}, checkout: {}, merge: {}, close: {} },
    issue: { create: {}, list: {}, view: {}, close: {} },
    repo: { create: {}, clone: {}, fork: {}, view: {} },
    run: { list: {}, view: {}, watch: {} },
    release: { create: {}, list: {}, view: {}, download: {} },
    auth: { login: {}, logout: {}, status: {} },
    api: {},
  },

  brew: {
    install: {},
    uninstall: {},
    update: {},
    upgrade: {},
    list: {},
    search: {},
    info: {},
    doctor: {},
    cleanup: {},
    services: { start: {}, stop: {}, restart: {}, list: {} },
    tap: {},
    untap: {},
    cask: { install: {}, uninstall: {} },
  },

  systemctl: {
    start: {},
    stop: {},
    restart: {},
    reload: {},
    status: {},
    enable: {},
    disable: {},
    'is-active': {},
    'is-enabled': {},
    daemon: { reload: {} },
    list: { units: {}, 'unit-files': {} },
  },

  terraform: {
    init: {},
    plan: {},
    apply: {},
    destroy: {},
    validate: {},
    fmt: {},
    show: {},
    state: { list: {}, show: {}, mv: {}, rm: {} },
    output: {},
    import: {},
    workspace: { list: {}, select: {}, new: {}, delete: {} },
  },

  helm: {
    install: {},
    upgrade: {},
    uninstall: {},
    list: {},
    repo: { add: {}, update: {}, list: {}, remove: {} },
    search: { repo: {}, hub: {} },
    show: { values: {}, chart: {} },
    template: {},
    rollback: {},
    history: {},
  },

  make: {
    build: {},
    test: {},
    clean: {},
    install: {},
    all: {},
  },

  './gradlew': {
    build: {},
    test: {},
    clean: {},
    bootRun: {},
    bootJar: {},
    assemble: {},
    check: {},
    jar: {},
    classes: {},
    compileJava: {},
    compileTestJava: {},
  },

  gradle: {
    build: {},
    test: {},
    clean: {},
    bootRun: {},
    bootJar: {},
    assemble: {},
    check: {},
    jar: {},
    classes: {},
    compileJava: {},
    compileTestJava: {},
  },

  './mvnw': {
    build: {},
    test: {},
    clean: {},
    package: {},
    install: {},
    deploy: {},
    compile: {},
    verify: {},
    'spring-boot:run': {},
  },

  mvn: {
    build: {},
    test: {},
    clean: {},
    package: {},
    install: {},
    deploy: {},
    compile: {},
    verify: {},
    'spring-boot:run': {},
  },
};

/**
 * 서브커맨드 사전에서 단어 확인
 * @param tool 도구 이름
 * @param words 확인할 단어들 (옵션 제외)
 * @returns 인식된 서브커맨드 목록
 */
export function matchSubcommands(tool: string, words: string[]): string[] {
  const dict = SUBCOMMAND_TOOLS[tool];
  if (!dict) return [];

  const result: string[] = [];
  let currentDict: SubcommandDict = dict;

  for (const word of words) {
    if (word in currentDict) {
      result.push(word);
      currentDict = currentDict[word];
    } else {
      // 사전에 없는 단어를 만나면 중단
      break;
    }
  }

  return result;
}

/**
 * 도구가 서브커맨드를 가지는지 확인
 */
export function hasSubcommands(tool: string): boolean {
  return tool in SUBCOMMAND_TOOLS;
}
