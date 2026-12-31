'use strict';

/*
 * View engine for the examples: renders views/<name>.hbs with Handlebars and places the
 * result in views/layouts/main.hbs as {{{body}}}.
 *
 * Handlebars is handed in by the example, which has it among its own dependencies:
 *
 *     app.engine('hbs', viewEngine(require('handlebars')));
 *     app.set('view engine', 'hbs');
 */

const fs = require('node:fs/promises');
const path = require('node:path');

module.exports = (handlebars) => async (file, options, callback) => {
    try {
        const layout = path.join(options.settings.views, 'layouts', 'main.hbs');
        const body = handlebars.compile(await fs.readFile(file, 'utf8'))(options);
        const page = handlebars.compile(await fs.readFile(layout, 'utf8'))({...options, body});
        callback(null, page);
    } catch (error) {
        callback(error);
    }
};
