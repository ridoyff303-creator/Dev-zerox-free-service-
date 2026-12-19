const express = require("express");
const admin = require("firebase-admin");
const path = require("path");
const app = express();
app.use(express.json({limit:"32kb"}));
admin.initializeApp({credential:admin.credential.applicationDefault(),databaseURL:"https://gggg-e53b6-default-rtdb.asia-southeast1.firebasedatabase.app"});
const db=admin.database();
const ADMIN_UID="rsvfa6Yvp5SDikmtBiPWXnvwc7A3";
async function requireAdmin(req,res,next){
  try{
    const h=req.headers.authorization||"";
    if(!h.startsWith("Bearer ")) return res.status(401).json({error:"Missing Firebase ID token"});
    const decoded=await admin.auth().verifyIdToken(h.slice(7));
    if(decoded.uid!==ADMIN_UID) return res.status(403).json({error:"Not an authorized admin"});
    req.admin=decoded;next();
  }catch(e){return res.status(401).json({error:"Invalid or expired login token"});}
}
app.use("/api",requireAdmin);
app.get("/api/licenses",async(req,res)=>{try{res.json((await db.ref("licenses").get()).val()||{});}catch(e){res.status(500).json({error:e.message});}});
app.put("/api/licenses/:key",async(req,res)=>{
  try{
    const key=req.params.key;
    if(!/^[A-Za-z0-9_-]{3,80}$/.test(key)) return res.status(400).json({error:"Invalid key format"});
    const {uid,expiryAt,status}=req.body||{};
    if(!Number.isSafeInteger(expiryAt)||expiryAt<=Date.now()) return res.status(400).json({error:"Expiry must be a future Unix-millisecond timestamp"});
    if(!["active","disabled"].includes(status)) return res.status(400).json({error:"Invalid status"});
    if(uid!==undefined && typeof uid!=="string") return res.status(400).json({error:"UID must be text"});
    const value={status,uid:uid||"",expiryAt,updatedAt:Date.now(),updatedBy:req.admin.uid};
    await db.ref("licenses/"+key).set(value);res.json({ok:true,key,value});
  }catch(e){res.status(500).json({error:e.message});}
});
app.delete("/api/licenses/:key",async(req,res)=>{try{await db.ref("licenses/"+req.params.key).remove();res.json({ok:true});}catch(e){res.status(500).json({error:e.message});}});
app.use(express.static(path.join(__dirname,"public")));
const port=process.env.PORT||3000;app.listen(port,"0.0.0.0",()=>console.log("FOX License Admin running on "+port));
