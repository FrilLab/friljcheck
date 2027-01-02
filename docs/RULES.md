# Initial rule catalog

All contextual rules have warning severity initially. Set `warnings-as-errors` or individual rule severity for stricter policy. The CLI's `rules` command is authoritative for effective severity. The source-based checks do not launch an application or prove runtime security.

| ID | Default | Scope | Behavior / evidence |
| --- | --- | --- | --- |
| FMT001 | error | Java | Safe trailing whitespace / final newline normalization differs. |
| FMT002 | warning | Java | Raw Unicode escape present; safe whitespace formatter deliberately skips the file. |
| JAVA001 | warning | Java | Empty catch block. Intentional exception suppression can be legitimate. |
| JAVA002 | warning | Java | String reference comparison; literal evidence in syntax mode, string types in compile mode. Ordinary null checks excluded. |
| JAVA003 | error | Java | `throw null` produces NPE; use an explicit throwable. |
| JAVA004 | warning | Java | Empty statement after an if condition. |
| JAVA005 | warning | Java | Constructed Throwable discarded; subtype evidence in compile mode, restricted fully qualified names in syntax mode. |
| SEC001 | warning | Java | Legacy digest via MessageDigest; purpose matters. |
| SEC002 | warning | Java | Legacy protocol via SSLContext. |
| SEC003 | warning | Java / properties | Nonempty literal on credential-like variable or selected Spring password property, including simple nonempty placeholder fallback. Literal value is not included in the finding. |
| SPR001 | warning | Spring transaction | Explicit/implicit same-class invocation of a method annotated with Spring's Transactional; overload and AspectJ limitations apply. |
| SPR002 | warning | Spring transaction | Private method annotated with Spring's Transactional; proxy mode may not intercept. |
| SPRSEC001 | warning | Spring Security | anyRequest().permitAll() in modeled authorization lambda rooted in an HttpSecurity parameter. Public endpoints can be intended. |
| SPRSEC002 | warning | Spring Security | Recognizable HttpSecurity CSRF disabling configuration; authentication context matters. |
| SPRSEC003 | warning | Spring Security | Recognizable HttpSecurity security headers disabling configuration. |
| SPRSEC004 | warning | Spring Security | NoOpPasswordEncoder.getInstance(); test/demo use may be intentional. |

Compiler PARSE/COMPILE diagnostics are not rule overrides: syntax is always parsed; typing is requested with `--compile`. Checks do not model all possible syntax forms or security behavior. Review warnings with project context and use real Spring Security tests for access-control decisions.
