const fs = require('fs');
const vm = require('vm');
const assert = require('assert');

// The real bundled ECharts runs its data, layout and symbol creation pipeline.
// Canvas drawing is stubbed because this check runs without a browser or native canvas.
function canvas() {
    const element = {
        nodeName: 'CANVAS', style: {}, width: 900, height: 550,
        setAttribute(key, value) {this[key] = value;},
        getAttribute(key) {return this[key];}
    };
    const context = new Proxy({
        canvas: element,
        measureText(text) {return {width: String(text).length * 8};},
        createLinearGradient() {return {addColorStop() {}};},
        createRadialGradient() {return {addColorStop() {}};}
    }, {get(object, key) {return key in object ? object[key] : () => {};}});
    element.getContext = () => context;
    return element;
}
const root = canvas();
const context = {console, setTimeout, clearTimeout, document: {getElementById() {return root;}}};
context.global = context;
vm.createContext(context);
vm.runInContext(fs.readFileSync('src/main/webapp/WEB-INF/js/echarts.js', 'utf8'), context);
context.echarts.setCanvasCreator(canvas);
vm.runInContext(fs.readFileSync('src/main/webapp/WEB-INF/js/main.js', 'utf8'), context);
const rows = [
    [{name: '北京市', value: 7612}], [{name: '河南省', value: 8253}],
    [{name: '香港特别行政区', value: 5857}], [{name: '澳门特别行政区', value: 7324}]
];
let chart;
try {
    context.orderChart(rows);
    chart = context.echarts.getInstanceByDom(root);
    const data = chart.getModel().getSeriesByIndex(0).getData();
    assert.strictEqual(data.count(), 4);
    for (let index = 0; index < data.count(); index++) {
        const point = data.getItemLayout(index);
        assert.ok(data.getItemGraphicEl(index), data.getName(index) + ' needs an actual symbol graphic');
        assert.notStrictEqual(data.getItemVisual(index, 'symbol'), 'none');
        assert.notStrictEqual(data.getItemVisual(index, 'opacity'), 0);
        assert.ok(!/rgba\([^)]*,\s*0\)$/.test(data.getItemVisual(index, 'color')), 'Marker must not be transparent');
        assert.ok(point.every(Number.isFinite), 'Marker coordinates must be finite');
        assert.ok(point[0] >= 0 && point[0] <= 900 && point[1] >= 0 && point[1] <= 550, 'Marker must be inside the chart');
    }
    context.orderChart([]);
    assert.strictEqual(chart.getModel().getSeriesByIndex(0).getData().count(), 0);
    context.orderChart(rows);
    assert.strictEqual(chart.getModel().getSeriesByIndex(0).getData().count(), 4);
    const colorRows = [
        [{name: '北京市', value: 100}], [{name: '河南省', value: 300}],
        [{name: '香港特别行政区', value: 500}], [{name: '澳门特别行政区', value: 700}],
        [{name: '台湾省', value: 1000}]
    ];
    context.orderChart(colorRows);
    const colors = chart.getModel().getSeriesByIndex(0).getData();
    const expected = ['rgba(0,255,6,1)', 'rgba(0,255,228,1)', 'rgba(251,0,255,1)', 'rgba(255,137,0,1)', 'rgba(255,0,20,1)'];
    expected.forEach((color, index) => {
        assert.strictEqual(colors.getItemVisual(index, 'color'), color,
            'Order-count colors must match the legend: green is low, red is high');
    });
    const legend = chart.getViewOfComponentModel(chart.getModel().getComponent('visualMap'));
    const legendItems = [];
    legend.group.traverse(element => {
        if (element.style && expected.includes(element.style.fill)) {
            legendItems.push({color: element.style.fill, y: element.transform ? element.transform[5] : 0});
        }
    });
    legendItems.sort((a, b) => a.y - b.y);
    assert.deepStrictEqual(legendItems.map(item => item.color), expected.slice().reverse(),
        'The top/high legend item must be red and the bottom/low item green');
    console.log('Bundled ECharts creates visible, positioned map symbols and restores them after refresh.');
} finally {
    if (chart) chart.dispose();
}
