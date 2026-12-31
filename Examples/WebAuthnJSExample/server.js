// index.js
const path = require('path');
const express = require('express');
const handlebars = require('handlebars');
const viewEngine = require('../lib/view-engine');
const {accessRequest} = require('../lib/radius-client');
const Keycloak = require('keycloak-connect');
var session = require('express-session');
const bodyParser = require('body-parser');

const memoryStore = new session.MemoryStore();

const keycloak = new Keycloak({
    store: memoryStore
});

const app = express();

app.use(bodyParser.urlencoded({extended: true}));
app.use(session({
    secret: 'mySecret',
    resave: false,
    saveUninitialized: true,
    store: memoryStore
}));

app.use(keycloak.middleware({
    logout: '/logout',
}));

app.engine('hbs', viewEngine(handlebars));
app.set('view engine', 'hbs');

app.set('views', path.join(__dirname, 'views'));

function tokenInfo(idToken) {
    const oneTimePassword = idToken[idToken.np];
    const userName = idToken[idToken.n];
    const realm = getRealmName(idToken.iss);
    return {
        oneTimePassword,
        userName,
        realm,
        exp: idToken.exp,
    }
}

function getRealmName(url) {
    const n = url.lastIndexOf('/');
    return url.substring(n + 1);
}

function renderUI(request, response, status) {
    // console.log("Access Token: "+JSON.parse(request.session['keycloak-token']).access_token);
    // since 2.0 the session password is in the ID token (and userinfo), never in the access token
    const {oneTimePassword, userName, exp, realm} = tokenInfo(request.kauth.grant.id_token.content);
    response.render('home', {
        name: userName,
        password: oneTimePassword,
        status,
        realm,
        exp: new Date(1000 * exp).toISOString()
    })
}


app.post('/', (request, response) => {
    accessRequest({
        secret: request.body.secret,
        userName: request.body.userName,
        password: request.body.oneTimePassword,
        realm: request.body.realm,
    }).then((result) => {
        console.log('result', result.code);
        renderUI(request, response, result.code === 'Access-Accept' ? 'SUCCESS' : 'REJECT');
    }).catch((error) => {
        console.log('error', error.message);
        renderUI(request, response, error.message);
    });
});


app.get('/', keycloak.protect(), (request, response) => {
    renderUI(request, response, "<<==");
});

app.listen(3000, ()=>{
    console.log('server: http://localhost:3000')
});

