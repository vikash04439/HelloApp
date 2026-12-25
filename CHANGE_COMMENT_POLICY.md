<!-- Author: vikash.k.prasad -->

# Change Comment Policy

All source code and comment-capable configuration files changed in the project must include a comment that clearly identifies the author. Keep the comment near the changed code or configuration. Do not add comments to formats that do not support comments, such as JSON, or to generated/binary files.

## Mandatory Author Rule

- For every code change, add or update a relevant comment with author name.
- The author name must always be exactly `vikash.k.prasad` if the code is written by individual me and 'viku.agent' is the code is written by AI. 
- Do not use any other author value in new comments.
- Use the comment syntax native to the file; do not make a file invalid to add attribution.

## Standard Java Comment Format

Use standard JavaDoc comments when documenting changed Java classes or methods. Include the `@author` tag.

### 1. Class-Level JavaDoc

```java
/**
 * <Short class description>
 *
 * @author vikash.k.prasad
 */
public class SampleService {
}
```

### 2. Method-Level JavaDoc

```java
/**
 * <Short method description>
 *
 * @author vikash.k.prasad
 */
public void processData() {
}
```

### 3. Other Comment-Capable Files

Use the file's native comment syntax, for example:

```text
# Author: vikash.k.prasad
```

For Markdown documentation, use an HTML comment:

```html
<!-- Author: vikash.k.prasad -->
```

### 4. Inline Change Note (for important logic updates)

```java
// Updated validation flow for edge-case handling
// Author: vikash.k.prasad
```

## Enforcement

Before finalizing any change, ensure every changed source or comment-capable configuration file includes an appropriate author comment with `vikash.k.prasad`. Do not add attribution comments to binary/generated files or formats that do not support comments.
