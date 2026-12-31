#!/usr/bin/env python3
"""Opt-in anonymous OMSP QR compatibility probe. Not part of the offline test suite.
No credentials or user input. Never displays, saves or follows the QR payload. One check per route.
"""
import concurrent.futures
import json
from pathlib import Path
import subprocess
import tempfile
import urllib.parse
import urllib.request

BASES = ('https://music.dev.yby.zone/', 'https://hx0elbtf.cn-nb1.rainapp.top/',
         'https://qm.dev.yby.zone/qq/', 'https://qm.dev.yby.zone/wechat/')
ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / 'app/src/main/java/zone/yby/edgemusic'
ZXING = ROOT / 'app/libs/zxing-core-3.4.1.jar'
BRIDGE = '''import java.io.*;
import java.util.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import zone.yby.edgemusic.QrAttempt;
import com.google.zxing.*;
import com.google.zxing.common.*;
import com.google.zxing.qrcode.*;
public final class Check {
 public static void main(String[] args) throws Exception {
  ImageIO.setUseCache(false);
  BufferedReader r = new BufferedReader(new InputStreamReader(System.in,"UTF-8"));
  String text = QrAttempt.payload(r.readLine(),r.readLine());
  String format; int w,h; int[] pixels;
  if(text.startsWith("data:")) {
   format="embedded-image";
   byte[] bytes=Base64.getDecoder().decode(text.substring(text.indexOf(',')+1));
   try(javax.imageio.stream.ImageInputStream s=ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
    javax.imageio.ImageReader reader=ImageIO.getImageReaders(s).next();
    try {
     reader.setInput(s); w=reader.getWidth(0); h=reader.getHeight(0);
     if(w<21||w>2048||h<21||h>2048)throw new IOException();
     BufferedImage img=reader.read(0); pixels=img.getRGB(0,0,w,h,null,0,w);
    } finally { reader.dispose(); }
   }
  } else {
   format="link"; w=h=540;
   Map<EncodeHintType,Object> hints=new EnumMap<>(EncodeHintType.class);
   hints.put(EncodeHintType.MARGIN,1); hints.put(EncodeHintType.CHARACTER_SET,"UTF-8");
   BitMatrix m=new QRCodeWriter().encode(text,BarcodeFormat.QR_CODE,w,h,hints);
   pixels=new int[w*h]; for(int y=0;y<h;y++) for(int x=0;x<w;x++) pixels[y*w+x]=m.get(x,y)?0xff000000:0xffffffff;
  }
  BinaryBitmap b=new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(w,h,pixels)));
  String value=new QRCodeReader().decode(b).getText();
  if(value==null||value.isEmpty()||(format.equals("link")&&!value.equals(text)))throw new IOException();
  System.out.println(format+" "+w+"x"+h+" ZXing-readable");
 }
}'''


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def check(base, classes):
    opener = urllib.request.build_opener(NoRedirect)
    result = [base]
    stage = 'key'
    try:
        params = ''
        for stage in ('key', 'create', 'check'):
            request = urllib.request.Request(base + 'connect/qr/' + stage + params,
                headers={'Client': 'EdgeMusic-30005000', 'Cache-Control': 'no-store, no-cache'})
            timeout = 35 if base == BASES[3] and stage == 'check' else 15
            with opener.open(request, timeout=timeout) as response:
                body = json.loads(response.read(1100001))
                if response.status != 200 or body.get('code') != 0 or not isinstance(body.get('data'), dict):
                    return result + [stage + ': invalid response']
                result.append(stage + ': 200/0')
                data = body['data']
            if stage == 'key':
                key = data['unikey']
                if not isinstance(key, str) or not 0 < len(key) <= 8192:
                    raise ValueError()
                params = '?' + urllib.parse.urlencode({'key': key})
            elif stage == 'create':
                fields = [data.get(k) or '' for k in ('qrurl', 'qrimg')]
                if any(not isinstance(x, str) or '\r' in x or '\n' in x for x in fields):
                    raise ValueError()
                run = subprocess.run(['java', '-Djava.awt.headless=true', '-Xmx96m', '-cp', str(classes)+':'+str(ZXING), 'Check'],
                    text=True, input='\n'.join(fields)+'\n', capture_output=True, timeout=20)
                result.append(run.stdout.strip() if run.returncode == 0 else 'QR parse/read failed')
            else:
                result.append('waiting' if str(data.get('status')) == '0' else 'not waiting')
    except Exception as error:
        result.append(stage + ': ' + type(error).__name__)
    return result


if __name__ == '__main__':
    with tempfile.TemporaryDirectory(prefix='edge-qr-probe-') as tmp:
        src = Path(tmp) / 'Check.java'
        src.write_text(BRIDGE)
        subprocess.run(['javac', '-cp', str(ZXING), '-d', tmp, str(src), str(JAVA/'QrAttempt.java'), str(JAVA/'NetEaseAuth.java')], check=True)
        with concurrent.futures.ThreadPoolExecutor(4) as pool:
            reports = list(pool.map(lambda b: check(b, tmp), BASES))
        for report in reports:
            print(' | '.join(report))
        if any('waiting' not in row or not any('ZXing-readable' in field for field in row) for row in reports):
            raise SystemExit(1)
