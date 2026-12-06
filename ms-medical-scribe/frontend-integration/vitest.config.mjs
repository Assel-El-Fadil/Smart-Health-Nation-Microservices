import path from 'node:path';
import {fileURLToPath} from 'node:url';
const root=path.resolve(path.dirname(fileURLToPath(import.meta.url)),'..');
const modules=path.join(root,'target/local-preview/node_modules');
export default {root,resolve:{alias:Object.fromEntries(['react','react-dom','@testing-library/react','@testing-library/user-event','vitest'].map(name=>[name,path.join(modules,name)]))},test:{environment:'jsdom',include:['frontend-integration/tests/*.test.jsx'],fileParallelism:false}};