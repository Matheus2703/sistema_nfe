// Manda o token CSRF do Spring Security em toda requisição do htmx.
document.addEventListener('htmx:configRequest', function (evento) {
    var token = document.querySelector('meta[name="_csrf"]');
    var cabecalho = document.querySelector('meta[name="_csrf_header"]');
    if (token && cabecalho) {
        evento.detail.headers[cabecalho.content] = token.content;
    }
});
