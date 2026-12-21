#!/bin/sh
# Writes the runtime configuration of the web client when the container starts, from PUFFIN_SERVER_URL (E-33):
# config.json, which the web client reads when it starts, and the Content-Security-Policy, which allows the browser
# to connect to that address. The entrypoint of the nginx image runs this script before nginx; if the script fails,
# the container stops.
set -eu

runtime_dir=/etc/nginx/runtime
server_url=${PUFFIN_SERVER_URL:-}

refuse() {
    echo "$0: PUFFIN_SERVER_URL is not a server address: '$server_url'" >&2
    echo "$0: Set it to the scheme, host name and, if needed, port of the Puffin server, such as" \
        "https://chat.example.org or http://localhost:8080, without path. An IP address does not work, because the" \
        "Content-Security-Policy cannot allow it. Leave it unset if web client and server share one address." >&2
    exit 1
}

if [ -n "$server_url" ]; then
    # Characters of an origin only. This keeps quotes, spaces, semicolons and line breaks out of the files below;
    # grep alone would accept a value whose first line is an address.
    case $server_url in
        *[!A-Za-z0-9.:/-]*) refuse ;;
    esac
    label='[A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?'
    printf '%s' "$server_url" | grep -Eiqx "https?://$label(\.$label)*(:[0-9]{1,5})?/?" || refuse
    server_url=${server_url%/}
    # A source in the Content-Security-Policy never matches an IP address, so the browser could not call the server.
    # A host whose last label is a number is an IPv4 address to the URL standard; IPv6 addresses fail the check above.
    host=${server_url#*://}
    host=${host%:*}
    if printf '%s' "${host##*.}" | grep -Eiqx '[0-9]+|0x[0-9a-f]*'; then
        refuse
    fi
    port=$(printf '%s' "$server_url" | sed -nE 's#^[^:]*://.*:([0-9]+)$#\1#p')
    if [ -n "$port" ] && { [ "$port" -lt 1 ] || [ "$port" -gt 65535 ]; }; then
        refuse
    fi
    printf '{"serverUrl":"%s"}\n' "$server_url" > "$runtime_dir/config.json"
    connect_src="'self' $server_url"
    echo "$0: The web client calls the server at $server_url."
else
    printf '{}\n' > "$runtime_dir/config.json"
    connect_src="'self'"
    echo "$0: PUFFIN_SERVER_URL is not set, so the web client calls the server on its own address."
fi

# Scripts, styles and fonts come from the web client's own address only. Inline styles are allowed because Angular
# adds component styles as <style> elements at runtime; inline scripts are not.
printf '%s\n' "add_header Content-Security-Policy \"default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; connect-src $connect_src; object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'\" always;" \
    > "$runtime_dir/content-security-policy.conf"
