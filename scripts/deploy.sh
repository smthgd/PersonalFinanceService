#!/usr/bin/env bash
set -euo pipefail

: "${DEPLOY_HOST:?Set DEPLOY_HOST}"
: "${DEPLOY_USER:?Set DEPLOY_USER}"
: "${DEPLOY_SSH_KEY:?Set DEPLOY_SSH_KEY}"
: "${DEPLOY_KNOWN_HOSTS:?Set DEPLOY_KNOWN_HOSTS}"
: "${FINANCE_IMAGE:?Set FINANCE_IMAGE}"

umask 077
ssh_dir="$(mktemp -d)"
trap 'rm -rf "$ssh_dir"' EXIT
printf '%s\n' "$DEPLOY_SSH_KEY" > "$ssh_dir/id"
printf '%s\n' "$DEPLOY_KNOWN_HOSTS" > "$ssh_dir/known_hosts"
unset DEPLOY_SSH_KEY DEPLOY_KNOWN_HOSTS

export ANSIBLE_HOST_KEY_CHECKING=True ANSIBLE_NOCOLOR=1
export ANSIBLE_SSH_COMMON_ARGS="-o UserKnownHostsFile=$ssh_dir/known_hosts -o StrictHostKeyChecking=yes -o IdentitiesOnly=yes -o BatchMode=yes"

playbook=(ansible-playbook -i ansible/inventory.yml ansible/deploy.yml --private-key "$ssh_dir/id")
"${playbook[@]}"
"${playbook[@]}" | tee "$ssh_dir/second-run.log"

if ! grep -Eq '^finance_server[[:space:]]*:[[:space:]]+ok=[1-9][0-9]*[[:space:]]+changed=0[[:space:]]+unreachable=0[[:space:]]+failed=0([[:space:]]|$)' "$ssh_dir/second-run.log"; then
  echo 'The second Ansible run did not confirm idempotency.' >&2
  exit 1
fi

if [[ -n "${GITHUB_STEP_SUMMARY:-}" ]]; then
  printf 'Deployed `%s`. HTTP health check passed and the second Ansible run reported `changed=0`.\n' \
    "$FINANCE_IMAGE" >> "$GITHUB_STEP_SUMMARY"
fi
