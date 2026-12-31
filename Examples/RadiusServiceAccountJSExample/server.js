const express = require('express');
const jwt = require('jsonwebtoken');
const handlebars = require('handlebars');
const viewEngine = require('../lib/view-engine');
const {accessRequest} = require('../lib/radius-client');
const session = require('express-session');
const path = require('path');
const bodyParser = require('body-parser');
const Keycloak = require('keycloak-connect');
const fs = require("fs");

const app = express();
const memoryStore = new session.MemoryStore();
app.use(session({
    secret: 'mySecret',
    resave: false,
    saveUninitialized: true,
    store: memoryStore,
}));

const keycloak = new Keycloak({
    store: memoryStore,
});

app.use(keycloak.middleware());

app.use(bodyParser.urlencoded({extended: true}));

app.engine('hbs', viewEngine(handlebars));
app.set('view engine', 'hbs');

app.set('views', path.join(__dirname, 'views'));

function renderUI(request, response, status) {
    response.render('home', {
        status,
    })
}

function readKeycloakJSON(){
    return JSON.parse(fs.readFileSync('keycloak.json','UTF-8'));
}


app.post('/serviceAccount', keycloak.protect(), async (request, response) => {
    const keycloakJson = readKeycloakJSON();
    accessRequest({
        secret: request.body.secret,
        userName: `${keycloakJson.resource}@${keycloakJson.realm}`,
        password: keycloakJson.credentials.secret,
        retries: 1,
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

app.listen(3001);

