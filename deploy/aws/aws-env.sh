# Sourced by the deploy/aws scripts. Uses AWS credentials already in the environment or
# an AWS CLI profile; otherwise reads them from the repo-root .env (git-ignored).
# Accepts the misspelled AWS_SECRET_ACCESS_KEY_ID as a fallback for AWS_SECRET_ACCESS_KEY.

_repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
if [[ -z "${AWS_ACCESS_KEY_ID:-}" && -z "${AWS_PROFILE:-}" && -f "$_repo_root/.env" ]]; then
  _get() { { grep -E "^$1=" "$_repo_root/.env" || true; } | head -1 | cut -d= -f2- | tr -d '\r"'"'"; }
  AWS_ACCESS_KEY_ID="$(_get AWS_ACCESS_KEY_ID)"
  AWS_SECRET_ACCESS_KEY="$(_get AWS_SECRET_ACCESS_KEY)"
  [[ -z "$AWS_SECRET_ACCESS_KEY" ]] && AWS_SECRET_ACCESS_KEY="$(_get AWS_SECRET_ACCESS_KEY_ID)"
  export AWS_ACCESS_KEY_ID AWS_SECRET_ACCESS_KEY
  unset -f _get
fi
export AWS_REGION="${AWS_REGION:-ap-south-1}"
export AWS_DEFAULT_REGION="$AWS_REGION"
export AWS_PAGER=""
unset _repo_root
