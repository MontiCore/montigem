#!/usr/bin/env bash
# Runs all slowtests on HEAD_SHA. If they fail, binary-searches the first-parent commits since
# BASE_SHA for the first failing one, rerunning only the classes that fail on HEAD_SHA but not on
# BASE_SHA. Commits that don't build are skipped as with git bisect skip.
#
# Outputs: result (green|culprit|still_red|flaky|no_tests|no_base), culprit, untested (skipped
# commits before the culprit), tests (failing classes), runs

set -uo pipefail

head_sha="${HEAD_SHA:?HEAD_SHA is required}"
base_sha="${BASE_SHA:-}"
base_green="${BASE_GREEN:-false}"
log_dir="slowtest-logs"
runs_file="$log_dir/runs.txt" # a file, as reruns run in subshells
tests_file=""

mkdir -p "$log_dir"
: > "$runs_file"

# outside the workspace, which is cleaned before each run
init_script="${RUNNER_TEMP:-/tmp}/slowtest-filter.gradle"
cat > "$init_script" << 'EOF'
// the test class may not exist at older commits
allprojects {
  tasks.withType(Test).configureEach {
    filter.failOnNoMatchingTests = false
  }
}
EOF

output() {
    echo "$1=$2"
    if [[ -n "${GITHUB_OUTPUT:-}" ]]; then
        echo "$1=$2" >> "$GITHUB_OUTPUT"
    fi
}

finish() {
    if [[ -n "$tests_file" ]]; then
        output tests "$(class_names "$tests_file")"
    fi
    output runs "$(wc -l < "$runs_file" | tr -d ' ')"
    exit 0
}

# simple class names, comma separated
class_names() {
    awk '{
        if ($2 == "*") { print $1 ":slowtest (outside of a test class)" }
        else { n = split($2, parts, "."); print parts[n] }
    }' "$1" | paste -sd, -
}

# keeps the Gradle, Maven and npm caches and the logs
checkout_clean() {
    git checkout -q -f --detach "$1"
    git clean -q -ffdx -e .gradle -e .m2 -e .npm -e "$log_dir"
}

# Usage: run_gradle <commit> <log name> <gradle args...>
run_gradle() {
    local sha="$1" name="$2"
    shift 2
    local log="$log_dir/$name-${sha:0:9}.log"
    local rc=0
    echo "::group::gradle $* at ${sha:0:9}: $(git log -1 --format=%s "$sha")"
    # shellcheck disable=SC2086 # several arguments per variable
    gradle "$@" --continue --stacktrace ${GRADLE_COMMON_ARGS:-} ${GRADLE_OPTS:-} > "$log" 2>&1 || rc=$?
    tail -n 60 "$log"
    echo "::endgroup::"
    echo "${sha:0:9} $name exit $rc" >> "$runs_file"
    # the working tree is cleaned before the next run
    failing_reports | while read -r xml; do
        mkdir -p "$log_dir/reports/$name-${sha:0:9}"
        cp --parents "${xml#./}" "$log_dir/reports/$name-${sha:0:9}/"
    done
    return "$rc"
}

failing_reports() {
    find . \( -name .git -o -name .gradle -o -name .m2 -o -name .npm -o -name node_modules -o -name "$log_dir" \) \
        -prune -o -path '*/build/test-results/slowtest/TEST-*.xml' -print |
        while read -r xml; do
            if grep -q -E '<testsuite [^>]*(failures|errors)="[1-9]' "$xml"; then
                echo "$xml"
            fi
        done
}

# "<project> <class>" lines; "*" is a failure outside of a test class (e.g. out of memory)
failing_classes() {
    failing_reports | while read -r xml; do
        local dir="${xml#./}" class
        dir="${dir%%/build/test-results/slowtest/*}"
        class="$(basename "$xml" .xml)"
        class="${class#TEST-}"
        # "Gradle Test Executor <n>", a space is "#20" in the file name
        if [[ "$class" == Gradle#20Test#20Executor* ]]; then
            class="*"
        fi
        echo ":${dir//\//:} $class"
    done | sort -u
}

# Reruns the given slowtest classes at the commit and prints those that fail.
# Returns 125 (as git bisect skip would) if Gradle fails without a failing class.
slowtest_classes_at() {
    local sha="$1" classes="$2"
    local -a args=()
    local project class dir last="" whole
    whole="$(awk '$2 == "*" { print $1 }' "$classes")" # projects that run their whole slowtest task
    checkout_clean "$sha"
    while read -r project class; do
        dir="${project#:}"
        if [[ ! -d "${dir//://}" ]]; then
            continue # project does not exist yet
        fi
        if [[ "$project" != "$last" ]]; then
            args+=("$project:slowtest")
            last="$project"
        fi
        if ! grep -qFx -- "$project" <<< "$whole"; then
            args+=(--tests "$class")
        fi
    done < "$classes"
    if [[ "${#args[@]}" -eq 0 ]]; then
        echo "None of the projects exists at ${sha:0:9}" >&2
        return 0
    fi

    local rc=0
    run_gradle "$sha" "rerun" -I "$init_script" "${args[@]}" >&2 || rc=$?
    # failures of other classes of a whole task still mean the commit is tested
    local all_failing failing=""
    all_failing="$(failing_classes)"
    if [[ -n "$all_failing" ]]; then
        failing="$(grep -Fx -f "$classes" <<< "$all_failing")"
    fi
    if [[ "$rc" -ne 0 && -z "$all_failing" ]]; then
        echo "::warning::Gradle fails at ${sha:0:9} without a failing test class, the classes could not run there" >&2
        return 125
    fi
    if [[ -n "$failing" ]]; then
        echo "$failing"
        echo "Fail at ${sha:0:9}: $(echo "$failing" | awk '{ print $2 }' | paste -sd' ' -)" >&2
    else
        echo "Pass at ${sha:0:9}" >&2
    fi
    return 0
}

gradle --version

# 1. execute all slowtests on the head of dev
checkout_clean "$head_sha"
if run_gradle "$head_sha" "slowtest" slowtest; then
    echo "The slowtests pass at ${head_sha:0:9}"
    output result green
    finish
fi

failing_classes > "$log_dir/failing-head.txt"
if [[ ! -s "$log_dir/failing-head.txt" ]]; then
    echo "::warning::Gradle fails at ${head_sha:0:9} without a failing test class (build failure?), no search"
    output result no_tests
    finish
fi
echo "Failing test classes at ${head_sha:0:9}:"
cat "$log_dir/failing-head.txt"
tests_file="$log_dir/failing-head.txt"

if [[ -z "$base_sha" ]] || ! git merge-base --is-ancestor "$base_sha" "$head_sha"; then
    echo "No previous run on the history of ${head_sha:0:9}, the failing commit is not searched."
    output result no_base
    finish
fi

# 2. leave out classes that already failed before
new="$log_dir/new-failures.txt"
base_untested=false
if [[ "$base_green" == "true" ]]; then
    echo "The slowtests passed at the previous run's commit ${base_sha:0:9}."
    : > "$log_dir/failing-base.txt"
elif ! slowtest_classes_at "$base_sha" "$log_dir/failing-head.txt" > "$log_dir/failing-base.txt"; then
    echo "The classes could not run at the previous run's commit ${base_sha:0:9}, all of them are searched."
    : > "$log_dir/failing-base.txt"
    base_untested=true
fi
grep -vFx -f "$log_dir/failing-base.txt" "$log_dir/failing-head.txt" > "$new"
if [[ ! -s "$new" ]]; then
    echo "All failing classes fail at the previous run's commit ${base_sha:0:9} as well."
    output result still_red
    finish
fi

# 3. leave out flaky failures by retesting
if ! slowtest_classes_at "$head_sha" "$new" > "$new.confirmed"; then
    echo "::warning::The classes could not run on the rerun at ${head_sha:0:9}, they count as failing as in the full run."
    cp "$new" "$new.confirmed"
fi
mv "$new.confirmed" "$new"
if [[ ! -s "$new" ]]; then
    echo "::warning::The failing classes pass on a rerun at ${head_sha:0:9}, they are flaky."
    output result flaky
    finish
fi
echo "New failures, searched for:"
cat "$new"
tests_file="$new"

# 4. binary search, oldest commit first, only tests dev commits (first-parent)
mapfile -t candidates < <(git rev-list --first-parent --reverse "$base_sha..$head_sha")
echo "${#candidates[@]} commit(s) since the previous run (${base_sha:0:9}):"
git log --first-parent --format='  %h %an: %s' "$base_sha..$head_sha"
if [[ "${#candidates[@]}" -eq 0 ]]; then
    echo "::warning::No commit since the previous run, which passed at ${base_sha:0:9}: the failures are flaky."
    output result flaky
    finish
fi

# candidates[lo] passes (-1: base_sha), candidates[hi] fails
lo=-1
hi=$((${#candidates[@]} - 1))
declare -A untested=()

# the middle between lo and hi, or the nearest index that is not untested
next_index() {
    local mid=$(((lo + hi) / 2)) d i
    for ((d = 0; d < hi - lo; d++)); do
        for i in $((mid + d)) $((mid - d)); do
            if ((i > lo && i < hi)) && [[ -z "${untested[$i]:-}" ]]; then
                echo "$i"
                return
            fi
        done
    done
}

while mid="$(next_index)" && [[ -n "$mid" ]]; do
    failing="$(slowtest_classes_at "${candidates[mid]}" "$new")"
    rc=$?
    if ((rc == 125)); then
        untested[$mid]=1
    elif [[ -z "$failing" ]]; then
        lo=$mid
    else
        hi=$mid
    fi
done

skipped=()
if ((lo == -1)) && [[ "$base_untested" == "true" ]]; then
    skipped+=("${base_sha:0:9}")
fi
for ((i = lo + 1; i < hi; i++)); do
    if [[ -n "${untested[$i]:-}" ]]; then
        skipped+=("${candidates[i]:0:9}")
    fi
done

echo "First failing commit: $(git log -1 --format='%h %an: %s' "${candidates[hi]}")"
if ((${#skipped[@]} > 0)); then
    echo "::warning::The classes could not run at ${skipped[*]} before it, the failure may come from there as well."
fi
output result culprit
output culprit "${candidates[hi]}"
output untested "$(IFS=,; echo "${skipped[*]}")"
finish
