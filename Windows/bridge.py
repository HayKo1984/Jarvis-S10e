"""Interactive Windows companion. Only predefined actions, one ADB device per session."""
import os, subprocess as sp, socketserver, threading, secrets, json, time, sys, pathlib, queue, tkinter as tk
from tkinter import messagebox
ROOT=pathlib.Path(__file__).resolve().parent
ADB=str(ROOT/'adb'/'adb.exe')
POW=os.path.join(os.environ['SystemRoot'],'System32','WindowsPowerShell','v1.0','powershell.exe')
def run(args,timeout=12):
    return sp.check_output(args,timeout=timeout,creationflags=sp.CREATE_NO_WINDOW,stderr=sp.STDOUT).decode('utf8','replace').strip()
def adb(*args):return run([ADB,*args])
def ps(script):
    return run([POW,'-NoProfile','-NonInteractive','-Command','[Console]::OutputEncoding=[Text.Encoding]::UTF8;'+script])[:1700]
def status():
    return ps("$o=Get-CimInstance Win32_OperatingSystem; 'Windows: '+$o.Caption; 'RAM frei: '+[math]::Round($o.FreePhysicalMemory/1MB,1)+' GiB'; 'C frei: '+[math]::Round((Get-PSDrive C).Free/1GB,1)+' GiB'")
def apps():
    return ps("Get-Process | Where-Object MainWindowTitle | Select-Object -ExpandProperty ProcessName -Unique | Sort-Object")
def screen():
    return ps("Add-Type -AssemblyName UIAutomationClient; [System.Windows.Automation.AutomationElement]::RootElement.FindAll([System.Windows.Automation.TreeScope]::Children,[System.Windows.Automation.Condition]::TrueCondition) | ForEach-Object {$_.Current.Name} | Where-Object {$_}")
def launch(exe):
    sp.Popen([os.path.join(os.environ['SystemRoot'],'System32',exe)])
    return "Programmstart angefordert."
ACTIONS={'status':status,'programme':apps,'fenster':screen,'rechner':lambda:launch('calc.exe'),'editor':lambda:launch('notepad.exe')}
class Server(socketserver.ThreadingTCPServer):
    daemon_threads=True
    def __init__(self):
        super().__init__(('127.0.0.1',0),Handler)
        self.pin=secrets.token_hex(8)
        self.failed=0
        self.lock=threading.Lock()
        self.requests=queue.Queue()
        self.end=time.monotonic()+3600
    def valid(self,key):
        with self.lock:
            if time.monotonic()>self.end or self.failed>=5:return False
            if not secrets.compare_digest(key.encode(),self.pin.encode()):
                self.failed+=1;return False
            return True
class Handler(socketserver.StreamRequestHandler):
    def handle(self):
        self.connection.settimeout(8)
        try:
            req=json.loads(self.rfile.readline(512))
            cmd=req['cmd']
            if not self.server.valid(req['key']):out='Kopplung ungültig oder abgelaufen.'
            elif cmd not in ACTIONS:out='Aktion nicht verfügbar.'
            else:
                reply=queue.Queue()
                self.server.requests.put((cmd,reply))
                out=reply.get(timeout=45)
        except Exception:out='Anfrage abgebrochen.'
        self.wfile.write((json.dumps({'answer':out})+'\n').encode())
def start():
    root=tk.Tk();root.title('Jarvis · USB');root.geometry('420x330')
    try:
        device=adb('get-serialno')
        server=Server()
        adb('reverse','localabstract:jarvis_pc','tcp:'+str(server.server_address[1]))
    except Exception:
        messagebox.showerror('USB','Genau ein autorisiertes Android-Gerät anschließen.');return
    threading.Thread(target=server.serve_forever,daemon=True).start()
    tk.Label(root,text='JARVIS   /   WINDOWS',font=('Segoe UI',15,'bold')).pack(pady=12)
    tk.Label(root,text='Code am Smartphone unter „Windows per USB“ eingeben').pack()
    tk.Label(root,text=server.pin,font=('Consolas',20)).pack(pady=8)
    info=tk.Label(root,text='Sitzung aktiv · maximal 60 Minuten');info.pack()
    tk.Label(root,text='Status und Programmliste werden auf Anfrage übertragen.\nFenstertitel und Programmstarts nur nach Bestätigung.').pack(pady=16)
    def close():
        server.end=0
        server.shutdown();server.server_close()
        try:adb('-s',device,'reverse','--remove','localabstract:jarvis_pc')
        except Exception:pass
        root.destroy()
    def poll():
        try:
            if server.failed>=5 or time.monotonic()>server.end or adb('get-serialno')!=device:return close()
        except Exception:return close()
        try:
            cmd,reply=server.requests.get_nowait()
            info.config(text='Letzte Anfrage: '+cmd)
            if cmd in ('status','programme') or messagebox.askyesno('Jarvis',{'fenster':'Fenstertitel an das Handy senden?','editor':'Editor öffnen?','rechner':'Rechner öffnen?'}[cmd]):
                try:reply.put(ACTIONS[cmd]() or 'Keine Treffer.')
                except Exception:reply.put('Windows-Abfrage fehlgeschlagen.')
            else:reply.put('Am PC abgelehnt.')
        except queue.Empty:pass
        root.after(1000,poll)
    tk.Button(root,text='Verbindung beenden',command=close).pack()
    root.protocol('WM_DELETE_WINDOW',close);root.after(500,poll);root.mainloop()
if __name__=='__main__':start()
