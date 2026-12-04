# Closure Compiler JSDoc Cheat-Sheet (`jvm25-vanilla-es6`)

Because **Google Closure Compiler** (`--checks_only`) type-checks our Pure Vanilla ES6 `.js` files directly on the JVM, use **Closure JSDoc syntax** (not TypeScript JSDoc) to avoid `JSC_TYPE_PARSE_ERROR`:

| Concept | Closure JSDoc *(Use This)* | TypeScript JSDoc *(Avoid)* |
| :--- | :--- | :--- |
| Non-null array | `!Array<string>` | `string[]` |
| String-keyed map | `!Object<string, string>` | `Record<string, string>` |
| Nullable primitive | `?number` or `(string\|null)` | `number \| null` |
| Optional parameter | `@param {string=} name` | `@param {string} [name]` |
| Optional object field | `{{ timeoutSeconds: (number\|undefined) }=}` | `{{ timeoutSeconds?: number }}` |
| Function type | `function(!ApiError): void` | `(err: ApiError) => void` |
| Typedef export | `/** @typedef {{ kind: string, data: (!Array<!Row>\|undefined) }} */ export let Remote;` *(one `@typedef` per block, attached to `export let`)* | String-literal unions (`'loading' \| 'ready'`) or multi-`@typedef` comments |
| DOM `getElementById` | `@return {?Element}` *(narrow with `instanceof HTMLElement` if needed)* | `@return {?HTMLElement}` |
| DOM narrowing | `if (event.target instanceof Node) { ... }` | implicit untyped `event.target` |

## Required Gradle Task Flags

Run Closure Compiler in an isolated `jsLint` configuration (never on `implementation` or `compileOnly` classpaths) with configuration-cache-safe inputs:

- `--checks_only`
- `--language_in=ECMASCRIPT_NEXT`
- `--module_resolution=BROWSER`
- `--warning_level=VERBOSE`
- `--jscomp_error=checkVars`
- `--jscomp_error=checkTypes`
- `--jscomp_error=moduleLoad`
- `--jscomp_error=duplicate`
- `--jscomp_error=const`
