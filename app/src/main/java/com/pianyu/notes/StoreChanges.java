package com.pianyu.notes;

import android.database.sqlite.SQLiteDatabase;

/** One notification after the outer SQLite commit. Access is serialized by the owning Store. */
final class StoreChanges {
    private final Runnable notifyCommitted;
    private Write current;

    StoreChanges(Runnable notifyCommitted){this.notifyCommitted=notifyCommitted;}
    void changed(){
        if(current==null)notifyCommitted.run();
        else current.dirty=true;
    }

    Write begin(SQLiteDatabase db){
        Write next=new Write(db,current);
        db.beginTransaction();
        current=next;
        return next;
    }

    final class Write implements AutoCloseable {
        private final SQLiteDatabase db;
        private final Write parent;
        private boolean dirty,successful,rolledBack;

        private Write(SQLiteDatabase db,Write parent){this.db=db;this.parent=parent;}
        void success(){
            db.setTransactionSuccessful();
            successful=true;
        }
        @Override public void close(){
            if(current!=this)throw new IllegalStateException("写入顺序异常");
            current=parent;
            boolean ended=false;
            try{
                db.endTransaction();
                ended=true;
            }finally{
                // SQLite rolls back the outer transaction if any nested transaction failed.
                if(parent!=null&&(!ended||!successful||rolledBack))parent.rolledBack=true;
            }
            if(successful&&!rolledBack&&dirty){
                if(parent!=null)parent.dirty=true;
                else if(!db.inTransaction())notifyCommitted.run();
            }
        }
    }
}
