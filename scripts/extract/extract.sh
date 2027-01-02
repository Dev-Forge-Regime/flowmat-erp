#!/usr/bin/env bash
# Takes the ERP modules out of FlowMat with their history, as a branch of this repository (docs/extraction.md).
#   scripts/extract/extract.sh <FlowMat clone> <commit> [area]
# Without an area the service's modules, as the branch flowmat-history. An area is a list of screens beside this file, such as
# web-shell for web-shell.txt, and gets a history and a branch of its own (flowmat-web-shell): a file is in one list only.
# The same commit gives the same commit ids, so running it again at a later one adds to the branch, and merging the
# branch brings only what is new. Changing the lists beside this file changes the ids: add to them only on purpose.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
repo=$(git -C "$here" rev-parse --show-toplevel)
source=$(cd "$1" && pwd)
commit=$(git -C "$source" rev-parse --verify "$2^{commit}")
area=${3:-}
branch=flowmat-${area:-history}
[ -z "$area" ] || [ -f "$here/$area.txt" ] || { echo "There is no list $area.txt." >&2; exit 1; }
[ "$(git -C "$source" rev-parse --is-shallow-repository)" = false ] || { echo "The FlowMat clone has to have its whole history." >&2; exit 1; }

python3 -c "import importlib.metadata as m, sys; sys.exit(m.version('git-filter-repo') != '2.47.0')" 2>/dev/null ||
	{ echo "Install git-filter-repo 2.47.0 (docs/extraction.md): another version may give other commit ids." >&2; exit 1; }

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
git init -q "$work/flowmat"
git -C "$work/flowmat" fetch -q --no-tags "file://$source" "$commit:refs/heads/extract"

# The backend was at the root first, then in flowmat_backend/, and its code in src/ before it was in modules/.
java=src/main/java/org/myweb/flowmat
tests=src/test/java/org/myweb/flowmat
{
if [ -n "$area" ]; then
	sed "s#^#flowmat_frontend/src/#" "$here/$area.txt"
	echo "flowmat_frontend/==>web/"
else
	while read -r module; do
		for root in "" flowmat_backend/; do
			echo "${root}${java}/domain/${module}/"
			echo "${root}modules/${module}/"
		done
	done < "$here/modules.txt"
	while read -r file; do
		for root in "" flowmat_backend/; do echo "${root}${java}/${file}"; done
		for module in platform project notification rule; do echo "flowmat_backend/modules/${module}/${java}/${file}"; done
	done < "$here/shared.txt"
	for root in "" flowmat_backend/; do echo "${root}${java}/batch/StockAlertBatchService.java"; done
	while read -r file; do
		for root in "" flowmat_backend/; do echo "${root}${tests}/${file}"; done
	done < "$here/tests.txt"
	echo "flowmat_backend/==>"
fi
} > "$work/paths"

# The owner's own addresses become the GitHub one. They are read from FlowMat's history, so none is written here.
noreply='108276412+SeolJhin@users.noreply.github.com'
git -C "$work/flowmat" log --format='%an%x09%ae%n%cn%x09%ce' extract | sort -u |
	awk -F'\t' -v to="$noreply" '$1 ~ /^(SeolJhin|Seoly|JinungSeol|JinUng Seol)$/ && $2 != to { print $2 }' | sort -u > "$work/addresses"
sed "s/.*/SeolJhin <$noreply> <&>/" "$work/addresses" > "$work/mailmap"

# A name such as @Scheduled in an old message would mention a person, and #12 would point at a pull request of this repository.
# One message goes on about a service that only FlowMat uses; its subject is kept.
{
	sed "s/.*/literal:&==>$noreply/" "$work/addresses"
	cat <<'RULES'
regex:(?<![\w.+-])@(?=[A-Za-z])==>
regex:(?<![\w/])#(?=\d)==>FlowMat-
regex:(?s)\n+POST /process-drafts.*==>\n
RULES
} > "$work/messages"

git -C "$work/flowmat" filter-repo --quiet --force --refs extract --paths-from-file "$work/paths" \
	--mailmap "$work/mailmap" --replace-message "$work/messages" --preserve-commit-hashes
git -C "$repo" fetch -q --no-tags "$work/flowmat" "+extract:refs/heads/$branch"
echo "$branch is $(git -C "$repo" rev-parse --short "$branch"): $(git -C "$repo" rev-list --count "$branch") commits of FlowMat up to ${commit:0:8}"
