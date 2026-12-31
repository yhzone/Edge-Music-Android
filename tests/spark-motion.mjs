// Offline differential against the official OSpark-Team/SparkUI v1.3.0 checkout, not bundled here.
import fs from 'node:fs';
import assert from 'node:assert/strict';
import {stripTypeScriptTypes} from 'node:module';
const [root, input] = process.argv.slice(2);
const read = file => fs.readFileSync(`${root}/${file}.ets`, 'utf8');
const moduleAt = file => import('data:text/javascript;base64,' + Buffer.from(stripTypeScriptTypes(read(file))).toString('base64'));
const {sparkTransitionSpec} = await moduleAt('components/transition/TransitionSpec');
const {drawBurst} = await moduleAt('components/particle-burst/BurstMotion');
const theme = read('theme/tokens/SparkTheme');
const [tokens,...rows] = fs.readFileSync(input, 'utf8').trim().split('\n').map(line => line.split(' ').map(Number));
const speeds = ['Fast','Normal','Slow'].map(key => +theme.match(new RegExp(`duration${key}: number = (\\d+)`))[1]);
const ease = JSON.parse(theme.match(/easeStandard: number\[\] = (\[[^\]]+\])/)[1]);
const [,duration,,offset] = tokens;
assert.deepEqual(tokens, [...speeds,offset,...ease]);
const near = (a,b,tol=1e-9) => assert.ok(Math.abs(a-b) < tol, `actual ${a}, expected ${b}`);
for (const forward of [true,false]) {
  const {enter,leave} = sparkTransitionSpec('shared-axis-x', forward);
  assert.equal(enter.translateX, `${forward ? offset : -offset}vp`);
  assert.equal(leave.translateX, `${forward ? -offset : offset}vp`);
  for (const side of [enter,leave]) {
    assert.equal(side.transformDelay,0); assert.equal(side.transformDuration,1);
    const fraction = t => Math.max(0,Math.min(1,(t-Math.round(duration*side.opacityDelay))/Math.round(duration*side.opacityDuration)));
    for (const [t,incoming,outgoing] of rows.slice(0,duration+1)) near(side===enter?incoming:outgoing, fraction(t), 1e-6);
  }
}
const dots = rows.slice(duration+1);
assert.ok(dots.length > 1000);
for (const [angle,start,end,delay,life,radius,phase,time,x,y,size,alpha] of dots) {
  const dot = {angle,start,end,delay,life,radius,phase,drift:1};
  const arcs = [];
  const ctx = {beginPath(){},clearRect(){},save(){},restore(){},clip(){},fill(){},arc(cx,cy,r){arcs.push([cx-1,cy-1,r,this.globalAlpha]);}};
  drawBurst(ctx,[dot],time,'#123456',0,1,2,2);
  assert.equal(arcs.length,3);
  for (const [k,n] of [x,y,size,alpha].entries()) near(arcs[2][k],n);
  near(arcs[1][2],size*2.1); near(arcs[1][3],alpha*.18);
}
console.log(`SparkUI v1.3.0 differential: speed/curve tokens, ${duration+1} axis samples per direction, ${dots.length} particle states matched`);
